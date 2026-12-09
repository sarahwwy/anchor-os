package com.anchoros.ledger;

import com.anchoros.common.ResourceNotFoundException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.Charset;
import java.nio.charset.CodingErrorAction;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 微信账单 CSV 导入（内存解析，不落盘，支持 UTF-8/GBK、可配置列映射、预览调整、哈希去重、整批撤销）。
 */
@Service
public class WechatBillImportService {

    private static final int MAX_ROWS = 20000;
    private static final long CACHE_TTL_MINUTES = 30;
    private static final Set<String> SKIP_STATES = Set.of("已退款", "已全额退款", "交易关闭", "支付失败", "已撤销");

    // 默认微信账单列名映射，可通过 preview 接口传入自定义映射覆盖
    public static final Map<String, String> DEFAULT_COLUMNS = Map.ofEntries(
            Map.entry("time", "交易时间"),
            Map.entry("txType", "交易类型"),
            Map.entry("merchant", "交易对方"),
            Map.entry("goods", "商品"),
            Map.entry("direction", "收/支"),
            Map.entry("amount", "金额(元)"),
            Map.entry("payMethod", "支付方式"),
            Map.entry("state", "当前状态"),
            Map.entry("txNo", "交易单号"),
            Map.entry("remark", "备注")
    );

    private final LedgerEntryMapper entryMapper;
    private final LedgerAccountMapper accountMapper;
    private final LedgerCategoryMapper categoryMapper;
    private final LedgerImportRuleMapper ruleMapper;
    private final LedgerService ledgerService;

    private final ConcurrentHashMap<String, CachedBatch> previewCache = new ConcurrentHashMap<>();

    public WechatBillImportService(
            LedgerEntryMapper entryMapper,
            LedgerAccountMapper accountMapper,
            LedgerCategoryMapper categoryMapper,
            LedgerImportRuleMapper ruleMapper,
            LedgerService ledgerService
    ) {
        this.entryMapper = entryMapper;
        this.accountMapper = accountMapper;
        this.categoryMapper = categoryMapper;
        this.ruleMapper = ruleMapper;
        this.ledgerService = ledgerService;
    }

    public Map<String, Object> preview(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new IllegalArgumentException("请上传微信账单 CSV 文件");
        }
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (Exception ex) {
            throw new IllegalArgumentException("读取上传文件失败: " + ex.getMessage());
        }

        ledgerService.ensureBuiltinCategories();
        String content = decodeText(bytes);
        List<String> lines = splitLines(content);

        int headerIdx = -1;
        List<String> headers = List.of();
        for (int i = 0; i < lines.size(); i++) {
            List<String> cols = parseCsvLine(lines.get(i));
            if (cols.stream().anyMatch(c -> c.contains("交易时间"))
                    && cols.stream().anyMatch(c -> c.contains("金额"))) {
                headerIdx = i;
                headers = cols.stream().map(String::trim).toList();
                break;
            }
        }
        if (headerIdx < 0) {
            throw new IllegalArgumentException("未识别到微信账单表头（需包含“交易时间”和“金额”列）");
        }

        int dataCount = lines.size() - headerIdx - 1;
        if (dataCount > MAX_ROWS) {
            throw new IllegalArgumentException("账单行数超过上限 " + MAX_ROWS + " 行");
        }

        Map<String, Integer> colIndex = new HashMap<>();
        for (int i = 0; i < headers.size(); i++) {
            colIndex.put(headers.get(i), i);
        }

        Set<String> existingHashes = new HashSet<>();
        for (LedgerEntry e : entryMapper.selectList(Wrappers.<LedgerEntry>lambdaQuery()
                .isNotNull(LedgerEntry::getImportHash))) {
            existingHashes.add(e.getImportHash());
        }

        List<LedgerImportRule> rules = ruleMapper.selectList(
                Wrappers.<LedgerImportRule>lambdaQuery().orderByDesc(LedgerImportRule::getId));
        List<LedgerCategory> categories = categoryMapper.selectList(
                Wrappers.<LedgerCategory>lambdaQuery().eq(LedgerCategory::getActive, true));
        Long defaultExpenseCat = findOtherCategoryId(categories, "EXPENSE");
        Long defaultIncomeCat = findOtherCategoryId(categories, "INCOME");

        List<PreviewRow> rows = new ArrayList<>();
        int importable = 0, duplicates = 0, skipped = 0, failed = 0;
        Set<String> seenInBatch = new HashSet<>();

        for (int i = headerIdx + 1; i < lines.size(); i++) {
            String raw = lines.get(i);
            if (raw.isBlank()) continue;
            int rowNo = i + 1;
            List<String> cols = parseCsvLine(raw);

            try {
                String timeStr = getCol(cols, colIndex, DEFAULT_COLUMNS.get("time"));
                String txType = getCol(cols, colIndex, DEFAULT_COLUMNS.get("txType"));
                String merchant = getCol(cols, colIndex, DEFAULT_COLUMNS.get("merchant"));
                String goods = getCol(cols, colIndex, DEFAULT_COLUMNS.get("goods"));
                String dirStr = getCol(cols, colIndex, DEFAULT_COLUMNS.get("direction"));
                String amountStr = getCol(cols, colIndex, DEFAULT_COLUMNS.get("amount"));
                String payMethod = getCol(cols, colIndex, DEFAULT_COLUMNS.get("payMethod"));
                String state = getCol(cols, colIndex, DEFAULT_COLUMNS.get("state"));
                String txNo = getCol(cols, colIndex, DEFAULT_COLUMNS.get("txNo"));
                String remark = getCol(cols, colIndex, DEFAULT_COLUMNS.get("remark"));

                LocalDateTime dt = parseDateTime(timeStr);
                BigDecimal amount = parseAmount(amountStr);
                String importHash = computeHash(txNo, timeStr, amount.toPlainString(), merchant, goods);

                String note = buildNote(goods, payMethod, remark, txType);
                String entryType = parseDirection(dirStr);
                String status = "IMPORTABLE";
                String reason = "";

                if (existingHashes.contains(importHash) || !seenInBatch.add(importHash)) {
                    status = "DUPLICATE";
                    reason = "重复，已跳过";
                    duplicates++;
                } else if (state != null && SKIP_STATES.stream().anyMatch(state::contains)) {
                    status = "SKIPPED";
                    reason = "状态为 " + state;
                    skipped++;
                } else if (entryType == null) {
                    status = "SKIPPED";
                    reason = "未识别收支方向（" + dirStr + "），已跳过";
                    skipped++;
                } else {
                    importable++;
                }

                Long suggestedCatId = matchCategory(merchant, goods, entryType, rules,
                        "INCOME".equals(entryType) ? defaultIncomeCat : defaultExpenseCat);

                rows.add(new PreviewRow(
                        rowNo,
                        dt.toLocalDate(),
                        dt.toLocalTime().format(DateTimeFormatter.ofPattern("HH:mm:ss")),
                        trimMax(merchant, 80),
                        trimMax(note, 300),
                        amount,
                        entryType,
                        suggestedCatId,
                        status,
                        reason,
                        importHash
                ));
            } catch (Exception ex) {
                failed++;
                rows.add(new PreviewRow(
                        rowNo, null, null, "", "", BigDecimal.ZERO, null, null,
                        "FAILED", ex.getMessage(), null
                ));
            }
        }

        evictExpired();
        String batchToken = UUID.randomUUID().toString().replace("-", "");
        previewCache.put(batchToken, new CachedBatch(rows, Instant.now()));

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("batchToken", batchToken);
        res.put("headers", headers);
        res.put("total", rows.size());
        res.put("importable", importable);
        res.put("duplicates", duplicates);
        res.put("skipped", skipped);
        res.put("failed", failed);
        res.put("rows", rows);
        return res;
    }

    @Transactional
    public Map<String, Object> commit(CommitRequest req) {
        if (req.batchToken() == null || req.batchToken().isBlank()) {
            throw new IllegalArgumentException("batchToken 不能为空");
        }
        CachedBatch cached = previewCache.get(req.batchToken());
        if (cached == null || cached.createdAt().plus(CACHE_TTL_MINUTES, ChronoUnit.MINUTES).isBefore(Instant.now())) {
            previewCache.remove(req.batchToken());
            throw new IllegalArgumentException("导入预览已过期，请重新上传账单");
        }
        if (req.accountId() == null) {
            throw new IllegalArgumentException("请选择入账账户");
        }
        LedgerAccount acc = accountMapper.selectById(req.accountId());
        if (acc == null || !Boolean.TRUE.equals(acc.getActive())) {
            throw new IllegalArgumentException("目标账户不存在或已停用");
        }

        Map<Integer, PreviewRow> rowMap = new HashMap<>();
        for (PreviewRow r : cached.rows()) {
            rowMap.put(r.rowNo(), r);
        }

        String batchNo = "WX" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + UUID.randomUUID().toString().substring(0, 4).toUpperCase(Locale.ROOT);
        Instant now = Instant.now();
        int imported = 0;

        List<CommitRowOverride> overrides = req.rows() != null ? req.rows() : List.of();
        for (CommitRowOverride ov : overrides) {
            if (!ov.include()) continue;
            PreviewRow src = rowMap.get(ov.rowNo());
            if (src == null || "FAILED".equals(src.status()) || "DUPLICATE".equals(src.status())) continue;

            // Double check DB uniqueness
            Long dup = entryMapper.selectCount(Wrappers.<LedgerEntry>lambdaQuery()
                    .eq(LedgerEntry::getImportHash, src.importHash()));
            if (dup != null && dup > 0) continue;

            String entryType = (ov.entryType() != null && !ov.entryType().isBlank())
                    ? ov.entryType().trim().toUpperCase(Locale.ROOT)
                    : src.entryType();
            if (!"EXPENSE".equals(entryType) && !"INCOME".equals(entryType)) continue;

            Long catId = ov.categoryId() != null ? ov.categoryId() : src.suggestedCategoryId();
            if (catId == null) continue;

            LedgerEntry entry = new LedgerEntry();
            entry.setEntryType(entryType);
            entry.setAmount(src.amount().setScale(2, RoundingMode.HALF_UP));
            entry.setEntryDate(src.date());
            entry.setEntryTime(src.time());
            entry.setAccountId(acc.getId());
            entry.setCategoryId(catId);
            entry.setMerchant(src.merchant());
            entry.setNote(src.note());
            entry.setSource("IMPORT");
            entry.setSourceRef("WECHAT");
            entry.setImportBatchNo(batchNo);
            entry.setImportHash(src.importHash());
            entry.setCreatedAt(now);
            entry.setUpdatedAt(now);
            entryMapper.insert(entry);
            imported++;

            if (Boolean.TRUE.equals(ov.rememberRule())) {
                String kw = (ov.ruleKeyword() != null && !ov.ruleKeyword().isBlank())
                        ? ov.ruleKeyword().trim()
                        : src.merchant();
                if (kw != null && !kw.isBlank()) {
                    LedgerImportRule rule = new LedgerImportRule();
                    rule.setKeyword(trimMax(kw, 80));
                    rule.setCategoryId(catId);
                    rule.setCreatedAt(now);
                    ruleMapper.insert(rule);
                }
            }
        }

        previewCache.remove(req.batchToken());
        return Map.of("batchNo", batchNo, "importedCount", imported);
    }

    @Transactional
    public int rollbackBatch(String batchNo) {
        if (batchNo == null || batchNo.isBlank()) {
            throw new IllegalArgumentException("批次号不能为空");
        }
        return entryMapper.delete(Wrappers.<LedgerEntry>lambdaQuery()
                .eq(LedgerEntry::getImportBatchNo, batchNo.trim()));
    }

    public List<LedgerImportRule> listRules() {
        return ruleMapper.selectList(Wrappers.<LedgerImportRule>lambdaQuery()
                .orderByDesc(LedgerImportRule::getId));
    }

    @Transactional
    public LedgerImportRule createRule(String keyword, Long categoryId) {
        if (keyword == null || keyword.isBlank() || categoryId == null) {
            throw new IllegalArgumentException("关键词和分类不能为空");
        }
        if (categoryMapper.selectById(categoryId) == null) {
            throw new ResourceNotFoundException("分类不存在: " + categoryId);
        }
        LedgerImportRule r = new LedgerImportRule();
        r.setKeyword(keyword.trim());
        r.setCategoryId(categoryId);
        r.setCreatedAt(Instant.now());
        ruleMapper.insert(r);
        return r;
    }

    @Transactional
    public void deleteRule(Long id) {
        ruleMapper.deleteById(id);
    }

    // ==================== 解析辅助 ====================

    private String decodeText(byte[] bytes) {
        int offset = 0;
        if (bytes.length >= 3 && (bytes[0] & 0xFF) == 0xEF && (bytes[1] & 0xFF) == 0xBB && (bytes[2] & 0xFF) == 0xBF) {
            offset = 3; // strip UTF-8 BOM
        }
        try {
            var decoder = StandardCharsets.UTF_8.newDecoder()
                    .onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT);
            return decoder.decode(ByteBuffer.wrap(bytes, offset, bytes.length - offset)).toString();
        } catch (CharacterCodingException ex) {
            return new String(bytes, Charset.forName("GBK"));
        }
    }

    private List<String> splitLines(String text) {
        List<String> lines = new ArrayList<>();
        for (String line : text.split("\\r?\\n")) {
            lines.add(line);
        }
        return lines;
    }

    private List<String> parseCsvLine(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length() && line.charAt(i + 1) == '"') {
                        cur.append('"');
                        i++;
                    } else {
                        inQuotes = false;
                    }
                } else {
                    cur.append(ch);
                }
            } else {
                if (ch == '"') {
                    inQuotes = true;
                } else if (ch == ',') {
                    out.add(cur.toString().trim());
                    cur.setLength(0);
                } else {
                    cur.append(ch);
                }
            }
        }
        out.add(cur.toString().trim());
        return out;
    }

    private String getCol(List<String> cols, Map<String, Integer> colIndex, String name) {
        Integer idx = colIndex.get(name);
        if (idx == null || idx < 0 || idx >= cols.size()) return "";
        return cols.get(idx).trim();
    }

    private LocalDateTime parseDateTime(String s) {
        if (s == null || s.isBlank()) {
            throw new IllegalArgumentException("交易时间为空");
        }
        String norm = s.trim().replace('/', '-');
        for (String pat : List.of("yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")) {
            try {
                return LocalDateTime.parse(norm, DateTimeFormatter.ofPattern(pat));
            } catch (Exception ignored) {
            }
        }
        try {
            return LocalDate.parse(norm, DateTimeFormatter.ISO_LOCAL_DATE).atStartOfDay();
        } catch (Exception ex) {
            throw new IllegalArgumentException("无法解析时间: " + s);
        }
    }

    private BigDecimal parseAmount(String s) {
        if (s == null || s.isBlank()) {
            throw new IllegalArgumentException("金额为空");
        }
        String cleaned = s.replace("¥", "").replace("￥", "").replace(",", "").trim();
        BigDecimal amt = new BigDecimal(cleaned).setScale(2, RoundingMode.HALF_UP);
        if (amt.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("金额必须大于 0");
        }
        return amt;
    }

    private String parseDirection(String dir) {
        if ("收入".equals(dir)) return "INCOME";
        if ("支出".equals(dir)) return "EXPENSE";
        return null;
    }

    private String computeHash(String txNo, String time, String amount, String merchant, String goods) {
        String raw = (txNo != null && !txNo.isBlank() && !"/".equals(txNo.trim()))
                ? "WXNO:" + txNo.trim()
                : "WXROW:" + time + "|" + amount + "|" + merchant + "|" + goods;
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(raw.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder();
            for (byte b : digest) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private Long matchCategory(
            String merchant,
            String goods,
            String entryType,
            List<LedgerImportRule> rules,
            Long fallbackCatId
    ) {
        String hay = ((merchant == null ? "" : merchant) + " " + (goods == null ? "" : goods)).toLowerCase(Locale.ROOT);
        for (LedgerImportRule r : rules) {
            if (r.getKeyword() != null && !r.getKeyword().isBlank()
                    && hay.contains(r.getKeyword().toLowerCase(Locale.ROOT))) {
                return r.getCategoryId();
            }
        }
        return fallbackCatId;
    }

    private Long findOtherCategoryId(List<LedgerCategory> cats, String direction) {
        return cats.stream()
                .filter(c -> direction.equals(c.getDirection()) && "其他".equals(c.getName()))
                .map(LedgerCategory::getId)
                .findFirst()
                .orElse(cats.stream()
                        .filter(c -> direction.equals(c.getDirection()))
                        .map(LedgerCategory::getId)
                        .findFirst()
                        .orElse(null));
    }

    private String buildNote(String goods, String payMethod, String remark, String txType) {
        List<String> parts = new ArrayList<>();
        if (goods != null && !goods.isBlank() && !"/".equals(goods)) parts.add(goods);
        if (payMethod != null && !payMethod.isBlank() && !"/".equals(payMethod)) parts.add("[" + payMethod + "]");
        if (remark != null && !remark.isBlank() && !"/".equals(remark)) parts.add(remark);
        if (parts.isEmpty() && txType != null && !txType.isBlank()) parts.add(txType);
        return String.join(" · ", parts);
    }

    private String trimMax(String s, int max) {
        if (s == null) return null;
        return s.length() > max ? s.substring(0, max) : s;
    }

    private void evictExpired() {
        Instant cutoff = Instant.now().minus(CACHE_TTL_MINUTES, ChronoUnit.MINUTES);
        previewCache.entrySet().removeIf(e -> e.getValue().createdAt().isBefore(cutoff));
    }

    public record PreviewRow(
            int rowNo,
            LocalDate date,
            String time,
            String merchant,
            String note,
            BigDecimal amount,
            String entryType,
            Long suggestedCategoryId,
            String status,
            String reason,
            String importHash
    ) {}

    private record CachedBatch(List<PreviewRow> rows, Instant createdAt) {}

    public record CommitRowOverride(
            int rowNo,
            boolean include,
            String entryType,
            Long categoryId,
            Boolean rememberRule,
            String ruleKeyword
    ) {}

    public record CommitRequest(
            String batchToken,
            Long accountId,
            List<CommitRowOverride> rows
    ) {}
}
