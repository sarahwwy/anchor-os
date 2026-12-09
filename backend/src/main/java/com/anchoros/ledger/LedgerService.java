package com.anchoros.ledger;

import com.anchoros.common.ConflictException;
import com.anchoros.common.ResourceNotFoundException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

@Service
public class LedgerService {

    public static final Set<String> ACCOUNT_TYPES = Set.of("CASH", "BANK", "EWALLET", "CREDIT", "INVEST");
    public static final Set<String> ENTRY_TYPES = Set.of("EXPENSE", "INCOME", "TRANSFER");
    public static final Set<String> DIRECTIONS = Set.of("EXPENSE", "INCOME");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("100000000");

    private final LedgerAccountMapper accountMapper;
    private final LedgerCategoryMapper categoryMapper;
    private final LedgerEntryMapper entryMapper;

    public LedgerService(
            LedgerAccountMapper accountMapper,
            LedgerCategoryMapper categoryMapper,
            LedgerEntryMapper entryMapper
    ) {
        this.accountMapper = accountMapper;
        this.categoryMapper = categoryMapper;
        this.entryMapper = entryMapper;
    }

    // ==================== 内置分类初始化 ====================

    @Transactional
    public synchronized void ensureBuiltinCategories() {
        Long count = categoryMapper.selectCount(null);
        if (count != null && count > 0) {
            return;
        }
        Instant now = Instant.now();
        List<String[]> expenses = List.of(
                new String[]{"餐饮", "🍜"},
                new String[]{"交通", "🚇"},
                new String[]{"购物", "🛍️"},
                new String[]{"居家", "🏠"},
                new String[]{"医疗", "🏥"},
                new String[]{"娱乐", "🎮"},
                new String[]{"学习", "📚"},
                new String[]{"人情", "🎁"},
                new String[]{"旅行", "✈️"},
                new String[]{"订阅", "🔁"},
                new String[]{"其他", "📦"}
        );
        for (String[] item : expenses) {
            insertBuiltinCategory(item[0], "EXPENSE", item[1], now);
        }
        List<String[]> incomes = List.of(
                new String[]{"工资", "💼"},
                new String[]{"奖金", "🏆"},
                new String[]{"理财收益", "📈"},
                new String[]{"报销", "🧾"},
                new String[]{"其他", "💰"}
        );
        for (String[] item : incomes) {
            insertBuiltinCategory(item[0], "INCOME", item[1], now);
        }
    }

    private void insertBuiltinCategory(String name, String direction, String icon, Instant now) {
        LedgerCategory cat = new LedgerCategory();
        cat.setName(name);
        cat.setDirection(direction);
        cat.setParentId(null);
        cat.setIcon(icon);
        cat.setBuiltin(true);
        cat.setActive(true);
        cat.setCreatedAt(now);
        cat.setUpdatedAt(now);
        categoryMapper.insert(cat);
    }

    // ==================== 账户管理 ====================

    public Map<String, Object> listAccounts() {
        List<LedgerAccount> accounts = accountMapper.selectList(
                Wrappers.<LedgerAccount>lambdaQuery()
                        .orderByAsc(LedgerAccount::getSortOrder)
                        .orderByAsc(LedgerAccount::getId));
        List<LedgerEntry> entries = entryMapper.selectList(null);

        Map<Long, BigDecimal> deltaMap = new HashMap<>();
        for (LedgerEntry e : entries) {
            BigDecimal amt = safeMoney(e.getAmount());
            if ("INCOME".equals(e.getEntryType())) {
                deltaMap.merge(e.getAccountId(), amt, BigDecimal::add);
            } else if ("EXPENSE".equals(e.getEntryType())) {
                deltaMap.merge(e.getAccountId(), amt.negate(), BigDecimal::add);
            } else if ("TRANSFER".equals(e.getEntryType())) {
                deltaMap.merge(e.getAccountId(), amt.negate(), BigDecimal::add);
                if (e.getToAccountId() != null) {
                    deltaMap.merge(e.getToAccountId(), amt, BigDecimal::add);
                }
            }
        }

        List<Map<String, Object>> items = new ArrayList<>();
        BigDecimal totalBalance = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (LedgerAccount acc : accounts) {
            BigDecimal initial = safeMoney(acc.getInitialBalance());
            BigDecimal current = initial.add(deltaMap.getOrDefault(acc.getId(), BigDecimal.ZERO))
                    .setScale(2, RoundingMode.HALF_UP);
            if (Boolean.TRUE.equals(acc.getActive())) {
                totalBalance = totalBalance.add(current);
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", acc.getId());
            row.put("name", acc.getName());
            row.put("accountType", acc.getAccountType());
            row.put("initialBalance", initial);
            row.put("currentBalance", current);
            row.put("active", acc.getActive());
            row.put("sortOrder", acc.getSortOrder());
            row.put("createdAt", acc.getCreatedAt());
            row.put("updatedAt", acc.getUpdatedAt());
            items.add(row);
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("items", items);
        result.put("totalBalance", totalBalance);
        return result;
    }

    @Transactional
    public LedgerAccount createAccount(AccountRequest req) {
        String name = requireNonBlank(req.name(), "账户名称不能为空");
        String type = normalizeAccountType(req.accountType());
        Long dup = accountMapper.selectCount(Wrappers.<LedgerAccount>lambdaQuery()
                .eq(LedgerAccount::getName, name));
        if (dup != null && dup > 0) {
            throw new IllegalArgumentException("账户名称已存在: " + name);
        }
        Instant now = Instant.now();
        LedgerAccount acc = new LedgerAccount();
        acc.setName(name);
        acc.setAccountType(type);
        acc.setInitialBalance(req.initialBalance() == null
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : req.initialBalance().setScale(2, RoundingMode.HALF_UP));
        acc.setActive(req.active() == null || req.active());
        acc.setSortOrder(req.sortOrder() == null ? 0 : req.sortOrder());
        acc.setCreatedAt(now);
        acc.setUpdatedAt(now);
        accountMapper.insert(acc);
        return acc;
    }

    @Transactional
    public LedgerAccount updateAccount(Long id, AccountRequest req) {
        LedgerAccount acc = accountMapper.selectById(id);
        if (acc == null) {
            throw new ResourceNotFoundException("账户不存在: " + id);
        }
        if (req.name() != null) {
            String name = requireNonBlank(req.name(), "账户名称不能为空");
            Long dup = accountMapper.selectCount(Wrappers.<LedgerAccount>lambdaQuery()
                    .eq(LedgerAccount::getName, name)
                    .ne(LedgerAccount::getId, id));
            if (dup != null && dup > 0) {
                throw new IllegalArgumentException("账户名称已存在: " + name);
            }
            acc.setName(name);
        }
        if (req.accountType() != null) {
            acc.setAccountType(normalizeAccountType(req.accountType()));
        }
        if (req.initialBalance() != null) {
            acc.setInitialBalance(req.initialBalance().setScale(2, RoundingMode.HALF_UP));
        }
        if (req.active() != null) {
            acc.setActive(req.active());
        }
        if (req.sortOrder() != null) {
            acc.setSortOrder(req.sortOrder());
        }
        acc.setUpdatedAt(Instant.now());
        accountMapper.updateById(acc);
        return acc;
    }

    @Transactional
    public LedgerAccount toggleAccountActive(Long id, boolean active) {
        LedgerAccount acc = accountMapper.selectById(id);
        if (acc == null) {
            throw new ResourceNotFoundException("账户不存在: " + id);
        }
        acc.setActive(active);
        acc.setUpdatedAt(Instant.now());
        accountMapper.updateById(acc);
        return acc;
    }

    @Transactional
    public void deleteAccount(Long id) {
        LedgerAccount acc = accountMapper.selectById(id);
        if (acc == null) {
            throw new ResourceNotFoundException("账户不存在: " + id);
        }
        Long used = entryMapper.selectCount(Wrappers.<LedgerEntry>lambdaQuery()
                .eq(LedgerEntry::getAccountId, id)
                .or()
                .eq(LedgerEntry::getToAccountId, id));
        if (used != null && used > 0) {
            throw new ConflictException("该账户已有流水记录，不能删除，请改为停用");
        }
        accountMapper.deleteById(id);
    }

    // ==================== 分类管理 ====================

    public List<LedgerCategory> listCategories(String direction) {
        ensureBuiltinCategories();
        LambdaQueryWrapper<LedgerCategory> q = Wrappers.<LedgerCategory>lambdaQuery()
                .orderByDesc(LedgerCategory::getBuiltin)
                .orderByAsc(LedgerCategory::getId);
        if (direction != null && !direction.isBlank()) {
            String dir = normalizeDirection(direction);
            q.eq(LedgerCategory::getDirection, dir);
        }
        return categoryMapper.selectList(q);
    }

    @Transactional
    public LedgerCategory createCategory(CategoryRequest req) {
        ensureBuiltinCategories();
        String name = requireNonBlank(req.name(), "分类名称不能为空");
        String direction = normalizeDirection(req.direction());
        if (req.parentId() != null) {
            LedgerCategory parent = categoryMapper.selectById(req.parentId());
            if (parent == null || !direction.equals(parent.getDirection())) {
                throw new IllegalArgumentException("父分类不存在或方向不一致");
            }
        }
        LambdaQueryWrapper<LedgerCategory> dupQ = Wrappers.<LedgerCategory>lambdaQuery()
                .eq(LedgerCategory::getDirection, direction)
                .eq(LedgerCategory::getName, name);
        if (req.parentId() == null) {
            dupQ.isNull(LedgerCategory::getParentId);
        } else {
            dupQ.eq(LedgerCategory::getParentId, req.parentId());
        }
        Long dup = categoryMapper.selectCount(dupQ);
        if (dup != null && dup > 0) {
            throw new IllegalArgumentException("分类已存在: " + name);
        }
        Instant now = Instant.now();
        LedgerCategory cat = new LedgerCategory();
        cat.setName(name);
        cat.setDirection(direction);
        cat.setParentId(req.parentId());
        cat.setIcon(req.icon() == null || req.icon().isBlank() ? "🏷️" : req.icon().trim());
        cat.setBuiltin(false);
        cat.setActive(req.active() == null || req.active());
        cat.setCreatedAt(now);
        cat.setUpdatedAt(now);
        categoryMapper.insert(cat);
        return cat;
    }

    @Transactional
    public LedgerCategory updateCategory(Long id, CategoryRequest req) {
        LedgerCategory cat = categoryMapper.selectById(id);
        if (cat == null) {
            throw new ResourceNotFoundException("分类不存在: " + id);
        }
        if (req.name() != null) {
            String name = requireNonBlank(req.name(), "分类名称不能为空");
            cat.setName(name);
        }
        if (req.icon() != null) {
            cat.setIcon(req.icon().trim());
        }
        if (req.active() != null) {
            cat.setActive(req.active());
        }
        cat.setUpdatedAt(Instant.now());
        categoryMapper.updateById(cat);
        return cat;
    }

    @Transactional
    public void deleteCategory(Long id) {
        LedgerCategory cat = categoryMapper.selectById(id);
        if (cat == null) {
            throw new ResourceNotFoundException("分类不存在: " + id);
        }
        if (Boolean.TRUE.equals(cat.getBuiltin())) {
            throw new ConflictException("内置分类不可删除，可改为停用");
        }
        Long usedEntries = entryMapper.selectCount(
                Wrappers.<LedgerEntry>lambdaQuery().eq(LedgerEntry::getCategoryId, id));
        if (usedEntries != null && usedEntries > 0) {
            throw new ConflictException("该分类已被记账流水使用，不能删除，请改为停用");
        }
        categoryMapper.deleteById(id);
    }

    // ==================== 流水管理 ====================

    public Map<String, Object> listEntries(
            String month,
            LocalDate from,
            LocalDate to,
            String entryType,
            Long categoryId,
            Long accountId,
            BigDecimal minAmount,
            BigDecimal maxAmount,
            String keyword,
            int page,
            int size
    ) {
        ensureBuiltinCategories();
        LocalDate start = from;
        LocalDate end = to;
        if ((start == null || end == null) && month != null && !month.isBlank()) {
            YearMonth ym = YearMonth.parse(month.trim());
            start = ym.atDay(1);
            end = ym.atEndOfMonth();
        }

        LambdaQueryWrapper<LedgerEntry> q = Wrappers.<LedgerEntry>lambdaQuery()
                .orderByDesc(LedgerEntry::getEntryDate)
                .orderByDesc(LedgerEntry::getId);
        if (start != null) q.ge(LedgerEntry::getEntryDate, start);
        if (end != null) q.le(LedgerEntry::getEntryDate, end);
        if (entryType != null && !entryType.isBlank()) {
            q.eq(LedgerEntry::getEntryType, normalizeEntryType(entryType));
        }
        if (categoryId != null) {
            q.eq(LedgerEntry::getCategoryId, categoryId);
        }
        if (accountId != null) {
            q.and(w -> w.eq(LedgerEntry::getAccountId, accountId)
                    .or().eq(LedgerEntry::getToAccountId, accountId));
        }
        if (minAmount != null) q.ge(LedgerEntry::getAmount, minAmount);
        if (maxAmount != null) q.le(LedgerEntry::getAmount, maxAmount);
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            q.and(w -> w.like(LedgerEntry::getMerchant, kw)
                    .or().like(LedgerEntry::getNote, kw)
                    .or().like(LedgerEntry::getTags, kw));
        }

        List<LedgerEntry> allMatched = entryMapper.selectList(q);

        BigDecimal totalIncome = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalExpense = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (LedgerEntry e : allMatched) {
            if ("INCOME".equals(e.getEntryType())) {
                totalIncome = totalIncome.add(safeMoney(e.getAmount()));
            } else if ("EXPENSE".equals(e.getEntryType())) {
                totalExpense = totalExpense.add(safeMoney(e.getAmount()));
            }
        }
        BigDecimal balance = totalIncome.subtract(totalExpense);

        int safePage = Math.max(1, page);
        int safeSize = Math.min(200, Math.max(1, size));
        int fromIdx = Math.min((safePage - 1) * safeSize, allMatched.size());
        int toIdx = Math.min(fromIdx + safeSize, allMatched.size());
        List<LedgerEntry> pageSlice = allMatched.subList(fromIdx, toIdx);

        Map<Long, LedgerAccount> accountMap = new HashMap<>();
        for (LedgerAccount a : accountMapper.selectList(null)) accountMap.put(a.getId(), a);
        Map<Long, LedgerCategory> categoryMap = new HashMap<>();
        for (LedgerCategory c : categoryMapper.selectList(null)) categoryMap.put(c.getId(), c);

        List<Map<String, Object>> items = new ArrayList<>(pageSlice.size());
        for (LedgerEntry e : pageSlice) {
            items.add(toEntryView(e, accountMap, categoryMap));
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("items", items);
        result.put("total", allMatched.size());
        result.put("page", safePage);
        result.put("size", safeSize);
        result.put("totalIncome", totalIncome);
        result.put("totalExpense", totalExpense);
        result.put("balance", balance);
        return result;
    }

    @Transactional
    public Map<String, Object> createEntry(EntryRequest req) {
        ensureBuiltinCategories();
        LedgerEntry entry = new LedgerEntry();
        applyAndValidateEntry(entry, req, true);
        Instant now = Instant.now();
        entry.setCreatedAt(now);
        entry.setUpdatedAt(now);
        entryMapper.insert(entry);
        return enrichSingleEntry(entry);
    }

    @Transactional
    public Map<String, Object> updateEntry(Long id, EntryRequest req) {
        ensureBuiltinCategories();
        LedgerEntry entry = entryMapper.selectById(id);
        if (entry == null) {
            throw new ResourceNotFoundException("流水不存在: " + id);
        }
        applyAndValidateEntry(entry, req, false);
        entry.setUpdatedAt(Instant.now());
        entryMapper.updateById(entry);
        return enrichSingleEntry(entry);
    }

    @Transactional
    public void deleteEntry(Long id) {
        LedgerEntry entry = entryMapper.selectById(id);
        if (entry == null) {
            throw new ResourceNotFoundException("流水不存在: " + id);
        }
        entryMapper.deleteById(id);
    }

    public Map<String, Object> recentUsed() {
        List<LedgerEntry> recent = entryMapper.selectList(
                Wrappers.<LedgerEntry>lambdaQuery()
                        .orderByDesc(LedgerEntry::getId)
                        .last("LIMIT 30"));
        LinkedHashSet<Long> accountIds = new LinkedHashSet<>();
        LinkedHashSet<Long> categoryIds = new LinkedHashSet<>();
        for (LedgerEntry e : recent) {
            if (e.getAccountId() != null) accountIds.add(e.getAccountId());
            if (e.getToAccountId() != null) accountIds.add(e.getToAccountId());
            if (e.getCategoryId() != null) categoryIds.add(e.getCategoryId());
        }
        return Map.of(
                "accountIds", new ArrayList<>(accountIds),
                "categoryIds", new ArrayList<>(categoryIds)
        );
    }

    // ==================== 校验与辅助 ====================

    private void applyAndValidateEntry(LedgerEntry entry, EntryRequest req, boolean isCreate) {
        String type = normalizeEntryType(req.entryType());
        BigDecimal amount = validateAmount(req.amount());
        LocalDate date = req.entryDate();
        if (date == null) {
            throw new IllegalArgumentException("记账日期不能为空");
        }
        if (date.isAfter(LocalDate.now().plusDays(365))) {
            throw new IllegalArgumentException("记账日期不能晚于今天起 365 天");
        }

        LedgerAccount acc = req.accountId() == null ? null : accountMapper.selectById(req.accountId());
        if (acc == null) {
            throw new IllegalArgumentException("账户不存在");
        }
        if (!Boolean.TRUE.equals(acc.getActive())) {
            throw new IllegalArgumentException("账户已停用，不能用于新流水: " + acc.getName());
        }

        Long toAccountId = null;
        Long categoryId = null;
        if ("TRANSFER".equals(type)) {
            if (req.toAccountId() == null) {
                throw new IllegalArgumentException("转账必须选择转入账户");
            }
            if (req.toAccountId().equals(req.accountId())) {
                throw new IllegalArgumentException("转出账户和转入账户不能相同");
            }
            LedgerAccount toAcc = accountMapper.selectById(req.toAccountId());
            if (toAcc == null) {
                throw new IllegalArgumentException("转入账户不存在");
            }
            if (!Boolean.TRUE.equals(toAcc.getActive())) {
                throw new IllegalArgumentException("转入账户已停用，不能用于新流水: " + toAcc.getName());
            }
            toAccountId = toAcc.getId();
        } else {
            if (req.categoryId() == null) {
                throw new IllegalArgumentException("请选择分类");
            }
            LedgerCategory cat = categoryMapper.selectById(req.categoryId());
            if (cat == null) {
                throw new IllegalArgumentException("分类不存在");
            }
            if (!Boolean.TRUE.equals(cat.getActive())) {
                throw new IllegalArgumentException("分类已停用: " + cat.getName());
            }
            if (!type.equals(cat.getDirection())) {
                throw new IllegalArgumentException("分类方向与流水类型不一致");
            }
            categoryId = cat.getId();
        }

        entry.setEntryType(type);
        entry.setAmount(amount);
        entry.setEntryDate(date);
        entry.setEntryTime(trimToNull(req.entryTime()));
        entry.setAccountId(acc.getId());
        entry.setToAccountId(toAccountId);
        entry.setCategoryId(categoryId);
        entry.setMerchant(trimToNull(req.merchant()));
        entry.setNote(trimToNull(req.note()));
        entry.setTags(trimToNull(req.tags()));
        entry.setAttachmentUrls(trimToNull(req.attachmentUrls()));
        if (isCreate) {
            entry.setSource(req.source() == null || req.source().isBlank() ? "MANUAL" : req.source().trim());
            entry.setSourceRef(trimToNull(req.sourceRef()));
        }
    }

    private BigDecimal validateAmount(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("金额必须大于 0");
        }
        if (amount.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("金额不能超过 1 亿");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("金额最多保留 2 位小数");
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
    }

    private Map<String, Object> enrichSingleEntry(LedgerEntry e) {
        Map<Long, LedgerAccount> accountMap = new HashMap<>();
        for (LedgerAccount a : accountMapper.selectList(null)) accountMap.put(a.getId(), a);
        Map<Long, LedgerCategory> categoryMap = new HashMap<>();
        for (LedgerCategory c : categoryMapper.selectList(null)) categoryMap.put(c.getId(), c);
        return toEntryView(e, accountMap, categoryMap);
    }

    private Map<String, Object> toEntryView(
            LedgerEntry e,
            Map<Long, LedgerAccount> accountMap,
            Map<Long, LedgerCategory> categoryMap
    ) {
        LedgerAccount acc = accountMap.get(e.getAccountId());
        LedgerAccount toAcc = e.getToAccountId() == null ? null : accountMap.get(e.getToAccountId());
        LedgerCategory cat = e.getCategoryId() == null ? null : categoryMap.get(e.getCategoryId());
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", e.getId());
        row.put("entryType", e.getEntryType());
        row.put("amount", safeMoney(e.getAmount()));
        row.put("entryDate", e.getEntryDate());
        row.put("entryTime", e.getEntryTime());
        row.put("accountId", e.getAccountId());
        row.put("accountName", acc != null ? acc.getName() : null);
        row.put("toAccountId", e.getToAccountId());
        row.put("toAccountName", toAcc != null ? toAcc.getName() : null);
        row.put("categoryId", e.getCategoryId());
        row.put("categoryName", cat != null ? cat.getName() : null);
        row.put("categoryIcon", cat != null ? cat.getIcon() : null);
        row.put("merchant", e.getMerchant());
        row.put("note", e.getNote());
        row.put("tags", e.getTags());
        row.put("source", e.getSource());
        row.put("sourceRef", e.getSourceRef());
        row.put("importBatchNo", e.getImportBatchNo());
        row.put("attachmentUrls", e.getAttachmentUrls());
        row.put("createdAt", e.getCreatedAt());
        row.put("updatedAt", e.getUpdatedAt());
        return row;
    }

    private BigDecimal safeMoney(BigDecimal v) {
        return v == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : v.setScale(2, RoundingMode.HALF_UP);
    }

    private String requireNonBlank(String s, String msg) {
        if (s == null || s.isBlank()) throw new IllegalArgumentException(msg);
        return s.trim();
    }

    private String trimToNull(String s) {
        if (s == null) return null;
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }

    private String normalizeAccountType(String type) {
        String t = requireNonBlank(type, "账户类型不能为空").toUpperCase(Locale.ROOT);
        if (!ACCOUNT_TYPES.contains(t)) {
            throw new IllegalArgumentException("不支持的账户类型: " + type);
        }
        return t;
    }

    private String normalizeEntryType(String type) {
        String t = requireNonBlank(type, "流水类型不能为空").toUpperCase(Locale.ROOT);
        if (!ENTRY_TYPES.contains(t)) {
            throw new IllegalArgumentException("不支持的流水类型: " + type);
        }
        return t;
    }

    private String normalizeDirection(String dir) {
        String d = requireNonBlank(dir, "分类方向不能为空").toUpperCase(Locale.ROOT);
        if (!DIRECTIONS.contains(d)) {
            throw new IllegalArgumentException("不支持的分类方向: " + dir);
        }
        return d;
    }

    public record AccountRequest(
            String name,
            String accountType,
            BigDecimal initialBalance,
            Boolean active,
            Integer sortOrder
    ) {}

    public record CategoryRequest(
            String name,
            String direction,
            Long parentId,
            String icon,
            Boolean active
    ) {}

    public record EntryRequest(
            String entryType,
            BigDecimal amount,
            LocalDate entryDate,
            String entryTime,
            Long accountId,
            Long toAccountId,
            Long categoryId,
            String merchant,
            String note,
            String tags,
            String attachmentUrls,
            String source,
            String sourceRef
    ) {}
}
