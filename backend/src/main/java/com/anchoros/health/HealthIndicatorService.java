package com.anchoros.health;

import com.anchoros.common.ResourceNotFoundException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class HealthIndicatorService {

    private final IndicatorDefinitionMapper defMapper;
    private final HealthIndicatorMapper indicatorMapper;

    public HealthIndicatorService(
            IndicatorDefinitionMapper defMapper,
            HealthIndicatorMapper indicatorMapper
    ) {
        this.defMapper = defMapper;
        this.indicatorMapper = indicatorMapper;
    }

    // ==================== 指标字典 ====================

    @Transactional
    public synchronized void ensureBuiltinDefinitions() {
        Long count = defMapper.selectCount(null);
        if (count != null && count > 0) {
            return;
        }
        Instant now = Instant.now();
        List<Object[]> builtins = List.of(
                new Object[]{"TC", "总胆固醇", "mmol/L", "血脂", "2.80", "5.20"},
                new Object[]{"TG", "甘油三酯", "mmol/L", "血脂", "0.45", "1.70"},
                new Object[]{"LDL_C", "低密度脂蛋白", "mmol/L", "血脂", "0.00", "3.40"},
                new Object[]{"HDL_C", "高密度脂蛋白", "mmol/L", "血脂", "1.00", "2.50"},
                new Object[]{"FBG", "空腹血糖", "mmol/L", "血糖", "3.90", "6.10"},
                new Object[]{"HBA1C", "糖化血红蛋白", "%", "血糖", "4.00", "6.00"},
                new Object[]{"ALT", "谷丙转氨酶", "U/L", "肝功", "0.0", "40.0"},
                new Object[]{"AST", "谷草转氨酶", "U/L", "肝功", "0.0", "40.0"},
                new Object[]{"CREA", "肌酐", "μmol/L", "肾功", "44.0", "106.0"},
                new Object[]{"BUN", "尿素氮", "mmol/L", "肾功", "2.90", "8.20"},
                new Object[]{"UA", "尿酸", "μmol/L", "尿酸", "150.0", "420.0"},
                new Object[]{"HGB", "血红蛋白", "g/L", "血常规", "115.0", "175.0"},
                new Object[]{"WBC", "白细胞", "10^9/L", "血常规", "3.50", "9.50"},
                new Object[]{"PLT", "血小板", "10^9/L", "血常规", "125.0", "350.0"},
                new Object[]{"RBC", "红细胞", "10^12/L", "血常规", "3.80", "5.80"},
                new Object[]{"TSH", "促甲状腺激素", "mIU/L", "甲状腺", "0.27", "4.20"},
                new Object[]{"FT3", "游离T3", "pmol/L", "甲状腺", "3.10", "6.80"},
                new Object[]{"FT4", "游离T4", "pmol/L", "甲状腺", "12.00", "22.00"},
                new Object[]{"SBP", "收缩压", "mmHg", "血压", "90", "139"},
                new Object[]{"DBP", "舒张压", "mmHg", "血压", "60", "89"},
                new Object[]{"HR", "静息心率", "bpm", "血压", "60", "100"},
                new Object[]{"WEIGHT", "体重", "kg", "体征", null, null},
                new Object[]{"BMI", "BMI", "kg/m²", "体征", "18.5", "23.9"},
                new Object[]{"WAIST", "腰围", "cm", "体征", null, null}
        );
        for (Object[] row : builtins) {
            IndicatorDefinition d = new IndicatorDefinition();
            d.setCode((String) row[0]);
            d.setName((String) row[1]);
            d.setUnit((String) row[2]);
            d.setCategory((String) row[3]);
            d.setDefaultRefLow(row[4] != null ? new BigDecimal((String) row[4]) : null);
            d.setDefaultRefHigh(row[5] != null ? new BigDecimal((String) row[5]) : null);
            d.setBuiltin(true);
            d.setActive(true);
            d.setCreatedAt(now);
            defMapper.insert(d);
        }
    }

    public List<IndicatorDefinition> listDefinitions() {
        ensureBuiltinDefinitions();
        return defMapper.selectList(Wrappers.<IndicatorDefinition>lambdaQuery()
                .orderByDesc(IndicatorDefinition::getBuiltin)
                .orderByAsc(IndicatorDefinition::getId));
    }

    @Transactional
    public IndicatorDefinition createCustomDefinition(CustomDefinitionRequest req) {
        ensureBuiltinDefinitions();
        if (req.name() == null || req.name().isBlank()) {
            throw new IllegalArgumentException("指标名称不能为空");
        }
        validateRefRange(req.defaultRefLow(), req.defaultRefHigh());
        long idx = Optional.ofNullable(defMapper.selectCount(null)).orElse(0L) + 1;
        String code = "CUSTOM_" + idx;
        while (defMapper.selectOne(Wrappers.<IndicatorDefinition>lambdaQuery()
                .eq(IndicatorDefinition::getCode, code)) != null) {
            idx++;
            code = "CUSTOM_" + idx;
        }
        IndicatorDefinition d = new IndicatorDefinition();
        d.setCode(code);
        d.setName(req.name().trim());
        d.setUnit(req.unit() != null ? req.unit().trim() : "");
        d.setCategory(req.category() != null && !req.category().isBlank() ? req.category().trim() : "其他");
        d.setDefaultRefLow(req.defaultRefLow());
        d.setDefaultRefHigh(req.defaultRefHigh());
        d.setBuiltin(false);
        d.setActive(true);
        d.setCreatedAt(Instant.now());
        defMapper.insert(d);
        return d;
    }

    @Transactional
    public IndicatorDefinition toggleDefinitionActive(Long id, boolean active) {
        IndicatorDefinition d = defMapper.selectById(id);
        if (d == null) {
            throw new ResourceNotFoundException("指标定义不存在: " + id);
        }
        d.setActive(active);
        defMapper.updateById(d);
        return d;
    }

    // ==================== 指标测量值 ====================

    @Transactional
    public List<Map<String, Object>> batchSave(BatchSaveRequest req) {
        ensureBuiltinDefinitions();
        if (req.measureDate() == null) {
            throw new IllegalArgumentException("测量日期不能为空");
        }
        if (req.items() == null || req.items().isEmpty()) {
            throw new IllegalArgumentException("请至少录入一项指标");
        }
        String source = (req.source() == null || req.source().isBlank())
                ? "MANUAL"
                : req.source().trim().toUpperCase(Locale.ROOT);

        Map<String, IndicatorDefinition> defMap = loadDefMap();
        Instant now = Instant.now();
        List<HealthIndicator> saved = new ArrayList<>();

        for (BatchItem item : req.items()) {
            if (item.code() == null || item.code().isBlank() || item.value() == null) {
                continue;
            }
            IndicatorDefinition def = defMap.get(item.code().trim());
            if (def == null) {
                throw new IllegalArgumentException("未知指标编码: " + item.code());
            }
            validateRefRange(item.refLow(), item.refHigh());

            LambdaQueryWrapper<HealthIndicator> dupQ = Wrappers.<HealthIndicator>lambdaQuery()
                    .eq(HealthIndicator::getIndicatorCode, def.getCode())
                    .eq(HealthIndicator::getMeasureDate, req.measureDate())
                    .eq(HealthIndicator::getSource, source);
            if (req.recordId() != null) {
                dupQ.eq(HealthIndicator::getRecordId, req.recordId());
            } else {
                dupQ.isNull(HealthIndicator::getRecordId);
            }
            HealthIndicator existing = indicatorMapper.selectOne(dupQ);

            String unit = (item.unit() != null && !item.unit().isBlank()) ? item.unit().trim() : def.getUnit();
            if (existing != null) {
                existing.setMeasureValue(item.value());
                existing.setUnit(unit);
                existing.setRefLow(item.refLow());
                existing.setRefHigh(item.refHigh());
                existing.setCaseId(req.caseId() != null ? req.caseId() : existing.getCaseId());
                existing.setBatchLabel(req.batchLabel() != null ? req.batchLabel().trim() : existing.getBatchLabel());
                existing.setNotes(item.notes() != null ? item.notes().trim() : existing.getNotes());
                existing.setUpdatedAt(now);
                indicatorMapper.updateById(existing);
                saved.add(existing);
            } else {
                HealthIndicator hi = new HealthIndicator();
                hi.setIndicatorCode(def.getCode());
                hi.setMeasureValue(item.value());
                hi.setUnit(unit);
                hi.setMeasureDate(req.measureDate());
                hi.setRefLow(item.refLow());
                hi.setRefHigh(item.refHigh());
                hi.setRecordId(req.recordId());
                hi.setCaseId(req.caseId());
                hi.setSource(source);
                hi.setBatchLabel(req.batchLabel() != null ? req.batchLabel().trim() : null);
                hi.setNotes(item.notes() != null ? item.notes().trim() : null);
                hi.setCreatedAt(now);
                hi.setUpdatedAt(now);
                indicatorMapper.insert(hi);
                saved.add(hi);
            }
        }
        return saved.stream().map(h -> toView(h, defMap)).toList();
    }

    public List<Map<String, Object>> listIndicators(
            String code,
            String category,
            LocalDate from,
            LocalDate to,
            Long caseId,
            Long recordId
    ) {
        ensureBuiltinDefinitions();
        Map<String, IndicatorDefinition> defMap = loadDefMap();
        LambdaQueryWrapper<HealthIndicator> q = Wrappers.<HealthIndicator>lambdaQuery()
                .orderByDesc(HealthIndicator::getMeasureDate)
                .orderByDesc(HealthIndicator::getId);
        if (code != null && !code.isBlank()) q.eq(HealthIndicator::getIndicatorCode, code.trim());
        if (from != null) q.ge(HealthIndicator::getMeasureDate, from);
        if (to != null) q.le(HealthIndicator::getMeasureDate, to);
        if (caseId != null) q.eq(HealthIndicator::getCaseId, caseId);
        if (recordId != null) q.eq(HealthIndicator::getRecordId, recordId);

        List<HealthIndicator> list = indicatorMapper.selectList(q);
        List<Map<String, Object>> out = new ArrayList<>();
        for (HealthIndicator hi : list) {
            IndicatorDefinition def = defMap.get(hi.getIndicatorCode());
            if (category != null && !category.isBlank()
                    && (def == null || !category.trim().equals(def.getCategory()))) {
                continue;
            }
            out.add(toView(hi, defMap));
        }
        return out;
    }

    @Transactional
    public Map<String, Object> updateIndicator(Long id, UpdateIndicatorRequest req) {
        ensureBuiltinDefinitions();
        HealthIndicator hi = indicatorMapper.selectById(id);
        if (hi == null) {
            throw new ResourceNotFoundException("指标记录不存在: " + id);
        }
        validateRefRange(req.refLow(), req.refHigh());
        if (req.value() != null) hi.setMeasureValue(req.value());
        if (req.unit() != null) hi.setUnit(req.unit().trim());
        if (req.measureDate() != null) hi.setMeasureDate(req.measureDate());
        hi.setRefLow(req.refLow());
        hi.setRefHigh(req.refHigh());
        if (req.notes() != null) hi.setNotes(req.notes().trim());
        hi.setUpdatedAt(Instant.now());
        indicatorMapper.updateById(hi);
        return toView(hi, loadDefMap());
    }

    @Transactional
    public void deleteIndicator(Long id) {
        if (indicatorMapper.deleteById(id) == 0) {
            throw new ResourceNotFoundException("指标记录不存在: " + id);
        }
    }

    // ==================== 趋势与对比 ====================

    public List<Map<String, Object>> trend(List<String> codes, String range) {
        ensureBuiltinDefinitions();
        if (codes == null || codes.isEmpty()) return List.of();
        LocalDate from = rangeToFromDate(range);
        Map<String, IndicatorDefinition> defMap = loadDefMap();

        List<Map<String, Object>> series = new ArrayList<>();
        for (String code : codes) {
            IndicatorDefinition def = defMap.get(code.trim());
            if (def == null) continue;
            LambdaQueryWrapper<HealthIndicator> q = Wrappers.<HealthIndicator>lambdaQuery()
                    .eq(HealthIndicator::getIndicatorCode, def.getCode())
                    .orderByAsc(HealthIndicator::getMeasureDate)
                    .orderByAsc(HealthIndicator::getId);
            if (from != null) q.ge(HealthIndicator::getMeasureDate, from);
            List<HealthIndicator> rows = indicatorMapper.selectList(q);

            List<Map<String, Object>> points = new ArrayList<>();
            for (HealthIndicator hi : rows) {
                Map<String, Object> pt = new LinkedHashMap<>();
                pt.put("id", hi.getId());
                pt.put("date", hi.getMeasureDate());
                pt.put("value", hi.getMeasureValue());
                pt.put("abnormalStatus", computeAbnormal(hi, def));
                pt.put("notes", hi.getNotes());
                points.add(pt);
            }

            Map<String, Object> s = new LinkedHashMap<>();
            s.put("code", def.getCode());
            s.put("name", def.getName());
            s.put("unit", def.getUnit());
            s.put("refLow", def.getDefaultRefLow());
            s.put("refHigh", def.getDefaultRefHigh());
            s.put("points", points);
            series.add(s);
        }
        return series;
    }

    public Map<String, Object> compare(LocalDate dateA, LocalDate dateB) {
        ensureBuiltinDefinitions();
        if (dateA == null || dateB == null) {
            throw new IllegalArgumentException("请选择两个对比日期");
        }
        Map<String, IndicatorDefinition> defMap = loadDefMap();

        Map<String, HealthIndicator> mapA = new LinkedHashMap<>();
        for (HealthIndicator h : indicatorMapper.selectList(Wrappers.<HealthIndicator>lambdaQuery()
                .eq(HealthIndicator::getMeasureDate, dateA))) {
            mapA.put(h.getIndicatorCode(), h);
        }
        Map<String, HealthIndicator> mapB = new LinkedHashMap<>();
        for (HealthIndicator h : indicatorMapper.selectList(Wrappers.<HealthIndicator>lambdaQuery()
                .eq(HealthIndicator::getMeasureDate, dateB))) {
            mapB.put(h.getIndicatorCode(), h);
        }

        LinkedHashSet<String> allCodes = new LinkedHashSet<>();
        allCodes.addAll(mapA.keySet());
        allCodes.addAll(mapB.keySet());

        List<Map<String, Object>> rows = new ArrayList<>();
        for (String code : allCodes) {
            IndicatorDefinition def = defMap.get(code);
            HealthIndicator a = mapA.get(code);
            HealthIndicator b = mapB.get(code);
            BigDecimal valA = a != null ? a.getMeasureValue() : null;
            BigDecimal valB = b != null ? b.getMeasureValue() : null;
            BigDecimal diff = (valA != null && valB != null) ? valB.subtract(valA) : null;
            BigDecimal diffPct = (diff != null && valA.compareTo(BigDecimal.ZERO) != 0)
                    ? diff.multiply(new BigDecimal("100")).divide(valA, 1, RoundingMode.HALF_UP)
                    : null;
            String direction = diff == null ? "NONE"
                    : (diff.compareTo(BigDecimal.ZERO) > 0 ? "UP"
                    : (diff.compareTo(BigDecimal.ZERO) < 0 ? "DOWN" : "FLAT"));

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("code", code);
            row.put("name", def != null ? def.getName() : code);
            row.put("unit", a != null ? a.getUnit() : (b != null ? b.getUnit() : (def != null ? def.getUnit() : "")));
            row.put("valueA", valA);
            row.put("statusA", a != null ? computeAbnormal(a, def) : null);
            row.put("valueB", valB);
            row.put("statusB", b != null ? computeAbnormal(b, def) : null);
            row.put("diff", diff);
            row.put("diffPercent", diffPct);
            row.put("direction", direction);
            rows.add(row);
        }
        return Map.of("dateA", dateA, "dateB", dateB, "rows", rows);
    }

    public List<Map<String, Object>> parseText(String text) {
        ensureBuiltinDefinitions();
        if (text == null || text.isBlank()) return List.of();
        List<IndicatorDefinition> defs = defMapper.selectList(null);
        List<Map<String, Object>> candidates = new ArrayList<>();

        Pattern numPat = Pattern.compile("(-?\\d+(?:\\.\\d+)?)");
        for (String line : text.split("[\\r\\n;；]+")) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            for (IndicatorDefinition def : defs) {
                String lower = trimmed.toLowerCase(Locale.ROOT);
                boolean matched = lower.contains(def.getName().toLowerCase(Locale.ROOT))
                        || lower.contains(def.getCode().toLowerCase(Locale.ROOT))
                        || ("LDL_C".equals(def.getCode()) && lower.contains("ldl"))
                        || ("HDL_C".equals(def.getCode()) && lower.contains("hdl"));
                if (!matched) continue;
                Matcher m = numPat.matcher(trimmed);
                if (m.find()) {
                    try {
                        BigDecimal val = new BigDecimal(m.group(1));
                        Map<String, Object> item = new LinkedHashMap<>();
                        item.put("code", def.getCode());
                        item.put("name", def.getName());
                        item.put("value", val);
                        item.put("unit", def.getUnit());
                        candidates.add(item);
                        break;
                    } catch (Exception ignored) {
                    }
                }
            }
        }
        return candidates;
    }

    public byte[] exportCsv(List<String> codes, String range) {
        ensureBuiltinDefinitions();
        LocalDate from = rangeToFromDate(range);
        Map<String, IndicatorDefinition> defMap = loadDefMap();

        LambdaQueryWrapper<HealthIndicator> q = Wrappers.<HealthIndicator>lambdaQuery()
                .orderByDesc(HealthIndicator::getMeasureDate)
                .orderByAsc(HealthIndicator::getIndicatorCode);
        if (codes != null && !codes.isEmpty()) q.in(HealthIndicator::getIndicatorCode, codes);
        if (from != null) q.ge(HealthIndicator::getMeasureDate, from);

        List<HealthIndicator> list = indicatorMapper.selectList(q);
        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF');
        sb.append("日期,指标编码,指标名称,数值,单位,参考下限,参考上限,状态,批次,备注\n");
        for (HealthIndicator hi : list) {
            IndicatorDefinition def = defMap.get(hi.getIndicatorCode());
            BigDecimal low = hi.getRefLow() != null ? hi.getRefLow() : (def != null ? def.getDefaultRefLow() : null);
            BigDecimal high = hi.getRefHigh() != null ? hi.getRefHigh() : (def != null ? def.getDefaultRefHigh() : null);
            sb.append(hi.getMeasureDate()).append(',')
              .append(hi.getIndicatorCode()).append(',')
              .append(def != null ? def.getName() : hi.getIndicatorCode()).append(',')
              .append(hi.getMeasureValue().toPlainString()).append(',')
              .append(hi.getUnit() != null ? hi.getUnit() : "").append(',')
              .append(low != null ? low.toPlainString() : "").append(',')
              .append(high != null ? high.toPlainString() : "").append(',')
              .append(computeAbnormal(hi, def)).append(',')
              .append(hi.getBatchLabel() != null ? hi.getBatchLabel() : "").append(',')
              .append(hi.getNotes() != null ? hi.getNotes().replace(",", " ") : "").append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    // ==================== 辅助 ====================

    public String computeAbnormal(HealthIndicator hi, IndicatorDefinition def) {
        BigDecimal low = hi.getRefLow() != null ? hi.getRefLow() : (def != null ? def.getDefaultRefLow() : null);
        BigDecimal high = hi.getRefHigh() != null ? hi.getRefHigh() : (def != null ? def.getDefaultRefHigh() : null);
        if (low == null && high == null) return "UNKNOWN";
        if (low != null && hi.getMeasureValue().compareTo(low) < 0) return "LOW";
        if (high != null && hi.getMeasureValue().compareTo(high) > 0) return "HIGH";
        return "NORMAL";
    }

    public Map<String, IndicatorDefinition> loadDefMap() {
        Map<String, IndicatorDefinition> map = new LinkedHashMap<>();
        for (IndicatorDefinition d : defMapper.selectList(null)) {
            map.put(d.getCode(), d);
        }
        return map;
    }

    private Map<String, Object> toView(HealthIndicator hi, Map<String, IndicatorDefinition> defMap) {
        IndicatorDefinition def = defMap.get(hi.getIndicatorCode());
        BigDecimal effLow = hi.getRefLow() != null ? hi.getRefLow() : (def != null ? def.getDefaultRefLow() : null);
        BigDecimal effHigh = hi.getRefHigh() != null ? hi.getRefHigh() : (def != null ? def.getDefaultRefHigh() : null);
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", hi.getId());
        m.put("indicatorCode", hi.getIndicatorCode());
        m.put("indicatorName", def != null ? def.getName() : hi.getIndicatorCode());
        m.put("category", def != null ? def.getCategory() : "其他");
        m.put("value", hi.getMeasureValue());
        m.put("unit", hi.getUnit());
        m.put("measureDate", hi.getMeasureDate());
        m.put("refLow", hi.getRefLow());
        m.put("refHigh", hi.getRefHigh());
        m.put("effectiveRefLow", effLow);
        m.put("effectiveRefHigh", effHigh);
        m.put("abnormalStatus", computeAbnormal(hi, def));
        m.put("recordId", hi.getRecordId());
        m.put("caseId", hi.getCaseId());
        m.put("source", hi.getSource());
        m.put("batchLabel", hi.getBatchLabel());
        m.put("notes", hi.getNotes());
        return m;
    }

    private void validateRefRange(BigDecimal low, BigDecimal high) {
        if (low != null && high != null && low.compareTo(high) > 0) {
            throw new IllegalArgumentException("参考范围下限不能大于上限");
        }
    }

    private LocalDate rangeToFromDate(String range) {
        if (range == null || range.isBlank() || "all".equalsIgnoreCase(range)) return null;
        if ("3m".equalsIgnoreCase(range)) return LocalDate.now().minusMonths(3);
        if ("1y".equalsIgnoreCase(range)) return LocalDate.now().minusYears(1);
        return null;
    }

    public record CustomDefinitionRequest(
            String name, String unit, String category, BigDecimal defaultRefLow, BigDecimal defaultRefHigh
    ) {}

    public record BatchItem(
            String code, BigDecimal value, String unit, BigDecimal refLow, BigDecimal refHigh, String notes
    ) {}

    public record BatchSaveRequest(
            LocalDate measureDate, String batchLabel, Long recordId, Long caseId, String source, List<BatchItem> items
    ) {}

    public record UpdateIndicatorRequest(
            BigDecimal value, String unit, LocalDate measureDate, BigDecimal refLow, BigDecimal refHigh, String notes
    ) {}
}
