package com.anchoros.ledger;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;

@Service
public class LedgerBudgetAndReportService {

    private static final BigDecimal MAX_AMOUNT = new BigDecimal("100000000");

    private final LedgerBudgetMapper budgetMapper;
    private final LedgerEntryMapper entryMapper;
    private final LedgerCategoryMapper categoryMapper;
    private final LedgerAccountMapper accountMapper;
    private final LedgerService ledgerService;

    public LedgerBudgetAndReportService(
            LedgerBudgetMapper budgetMapper,
            LedgerEntryMapper entryMapper,
            LedgerCategoryMapper categoryMapper,
            LedgerAccountMapper accountMapper,
            LedgerService ledgerService
    ) {
        this.budgetMapper = budgetMapper;
        this.entryMapper = entryMapper;
        this.categoryMapper = categoryMapper;
        this.accountMapper = accountMapper;
        this.ledgerService = ledgerService;
    }

    // ==================== 预算 ====================

    public Map<String, Object> getBudgets(String monthStr) {
        ledgerService.ensureBuiltinCategories();
        YearMonth ym = parseMonthOrCurrent(monthStr);
        String month = ym.toString();

        List<LedgerBudget> budgets = budgetMapper.selectList(
                Wrappers.<LedgerBudget>lambdaQuery().eq(LedgerBudget::getBudgetMonth, month));
        Map<Long, BigDecimal> budgetMap = new HashMap<>();
        for (LedgerBudget b : budgets) {
            budgetMap.put(b.getCategoryId(), safeMoney(b.getAmount()));
        }

        List<LedgerEntry> monthExpenses = entryMapper.selectList(
                Wrappers.<LedgerEntry>lambdaQuery()
                        .eq(LedgerEntry::getEntryType, "EXPENSE")
                        .ge(LedgerEntry::getEntryDate, ym.atDay(1))
                        .le(LedgerEntry::getEntryDate, ym.atEndOfMonth()));

        BigDecimal totalSpent = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        Map<Long, BigDecimal> spentByCat = new HashMap<>();
        for (LedgerEntry e : monthExpenses) {
            BigDecimal amt = safeMoney(e.getAmount());
            totalSpent = totalSpent.add(amt);
            if (e.getCategoryId() != null) {
                spentByCat.merge(e.getCategoryId(), amt, BigDecimal::add);
            }
        }

        BigDecimal totalBudgetAmt = budgetMap.get(0L);
        Map<String, Object> totalBudget = buildProgress(totalBudgetAmt, totalSpent);

        List<LedgerCategory> expenseCats = categoryMapper.selectList(
                Wrappers.<LedgerCategory>lambdaQuery()
                        .eq(LedgerCategory::getDirection, "EXPENSE")
                        .eq(LedgerCategory::getActive, true)
                        .orderByDesc(LedgerCategory::getBuiltin)
                        .orderByAsc(LedgerCategory::getId));

        List<Map<String, Object>> categoryRows = new ArrayList<>();
        for (LedgerCategory c : expenseCats) {
            BigDecimal catBudget = budgetMap.get(c.getId());
            BigDecimal catSpent = spentByCat.getOrDefault(c.getId(), BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP));
            Map<String, Object> row = buildProgress(catBudget, catSpent);
            row.put("categoryId", c.getId());
            row.put("categoryName", c.getName());
            row.put("categoryIcon", c.getIcon());
            categoryRows.add(row);
        }

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("month", month);
        res.put("totalBudget", totalBudget);
        res.put("categories", categoryRows);
        return res;
    }

    @Transactional
    public Map<String, Object> saveBudgets(SaveBudgetsRequest req) {
        ledgerService.ensureBuiltinCategories();
        YearMonth ym = parseMonthOrCurrent(req.month());
        String month = ym.toString();

        if (req.totalAmount() != null) {
            upsertBudget(month, 0L, req.totalAmount());
        }
        if (req.items() != null) {
            for (CategoryBudgetItem item : req.items()) {
                if (item.categoryId() == null || item.categoryId() <= 0) {
                    throw new IllegalArgumentException("分类 ID 无效");
                }
                LedgerCategory cat = categoryMapper.selectById(item.categoryId());
                if (cat == null || !"EXPENSE".equals(cat.getDirection())) {
                    throw new IllegalArgumentException("仅支持为支出分类设置预算: " + item.categoryId());
                }
                upsertBudget(month, item.categoryId(), item.amount());
            }
        }
        return getBudgets(month);
    }

    @Transactional
    public Map<String, Object> copyBudgets(String fromMonthStr, String toMonthStr) {
        YearMonth fromYm = parseMonthOrThrow(fromMonthStr, "来源月份不能为空");
        YearMonth toYm = parseMonthOrThrow(toMonthStr, "目标月份不能为空");
        if (fromYm.equals(toYm)) {
            throw new IllegalArgumentException("来源月份和目标月份不能相同");
        }
        List<LedgerBudget> source = budgetMapper.selectList(
                Wrappers.<LedgerBudget>lambdaQuery().eq(LedgerBudget::getBudgetMonth, fromYm.toString()));
        budgetMapper.delete(Wrappers.<LedgerBudget>lambdaQuery().eq(LedgerBudget::getBudgetMonth, toYm.toString()));

        Instant now = Instant.now();
        for (LedgerBudget b : source) {
            LedgerBudget copy = new LedgerBudget();
            copy.setBudgetMonth(toYm.toString());
            copy.setCategoryId(b.getCategoryId());
            copy.setAmount(safeMoney(b.getAmount()));
            copy.setCreatedAt(now);
            copy.setUpdatedAt(now);
            budgetMapper.insert(copy);
        }
        return getBudgets(toYm.toString());
    }

    private void upsertBudget(String month, Long categoryId, BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            budgetMapper.delete(Wrappers.<LedgerBudget>lambdaQuery()
                    .eq(LedgerBudget::getBudgetMonth, month)
                    .eq(LedgerBudget::getCategoryId, categoryId));
            return;
        }
        if (amount.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("预算金额不能超过 1 亿");
        }
        BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP);
        LedgerBudget existing = budgetMapper.selectOne(Wrappers.<LedgerBudget>lambdaQuery()
                .eq(LedgerBudget::getBudgetMonth, month)
                .eq(LedgerBudget::getCategoryId, categoryId));
        Instant now = Instant.now();
        if (existing == null) {
            LedgerBudget b = new LedgerBudget();
            b.setBudgetMonth(month);
            b.setCategoryId(categoryId);
            b.setAmount(scaled);
            b.setCreatedAt(now);
            b.setUpdatedAt(now);
            budgetMapper.insert(b);
        } else {
            existing.setAmount(scaled);
            existing.setUpdatedAt(now);
            budgetMapper.updateById(existing);
        }
    }

    private Map<String, Object> buildProgress(BigDecimal budgetAmt, BigDecimal spent) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("amount", budgetAmt);
        map.put("spent", safeMoney(spent));
        if (budgetAmt == null || budgetAmt.compareTo(BigDecimal.ZERO) <= 0) {
            map.put("remaining", null);
            map.put("percent", 0);
            map.put("status", "UNSET");
        } else {
            BigDecimal remaining = budgetAmt.subtract(spent).setScale(2, RoundingMode.HALF_UP);
            BigDecimal pct = spent.multiply(new BigDecimal("100"))
                    .divide(budgetAmt, 1, RoundingMode.HALF_UP);
            String status = pct.compareTo(new BigDecimal("100")) > 0 ? "EXCEEDED"
                    : (pct.compareTo(new BigDecimal("80")) >= 0 ? "WARNING" : "OK");
            map.put("remaining", remaining);
            map.put("percent", pct);
            map.put("status", status);
        }
        return map;
    }

    // ==================== 报表 ====================

    public Map<String, Object> monthlyReport(String monthStr) {
        ledgerService.ensureBuiltinCategories();
        YearMonth ym = parseMonthOrCurrent(monthStr);
        List<LedgerEntry> entries = entryMapper.selectList(
                Wrappers.<LedgerEntry>lambdaQuery()
                        .ne(LedgerEntry::getEntryType, "TRANSFER")
                        .ge(LedgerEntry::getEntryDate, ym.atDay(1))
                        .le(LedgerEntry::getEntryDate, ym.atEndOfMonth()));

        BigDecimal totalIncome = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalExpense = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        Map<Long, BigDecimal> expByCat = new HashMap<>();
        Map<String, BigDecimal> merchantAmt = new HashMap<>();
        Map<String, Integer> merchantCount = new HashMap<>();

        for (LedgerEntry e : entries) {
            BigDecimal amt = safeMoney(e.getAmount());
            if ("INCOME".equals(e.getEntryType())) {
                totalIncome = totalIncome.add(amt);
            } else if ("EXPENSE".equals(e.getEntryType())) {
                totalExpense = totalExpense.add(amt);
                if (e.getCategoryId() != null) {
                    expByCat.merge(e.getCategoryId(), amt, BigDecimal::add);
                }
                String m = e.getMerchant();
                if (m != null && !m.isBlank()) {
                    merchantAmt.merge(m.trim(), amt, BigDecimal::add);
                    merchantCount.merge(m.trim(), 1, Integer::sum);
                }
            }
        }

        BigDecimal balance = totalIncome.subtract(totalExpense);
        BigDecimal savingsRate = totalIncome.compareTo(BigDecimal.ZERO) > 0
                ? balance.multiply(new BigDecimal("100")).divide(totalIncome, 1, RoundingMode.HALF_UP)
                : BigDecimal.ZERO.setScale(1, RoundingMode.HALF_UP);

        Map<Long, LedgerCategory> catMap = new HashMap<>();
        for (LedgerCategory c : categoryMapper.selectList(null)) catMap.put(c.getId(), c);

        List<Map<String, Object>> categoryStats = new ArrayList<>();
        for (var entry : expByCat.entrySet()) {
            LedgerCategory cat = catMap.get(entry.getKey());
            BigDecimal amt = entry.getValue().setScale(2, RoundingMode.HALF_UP);
            BigDecimal pct = totalExpense.compareTo(BigDecimal.ZERO) > 0
                    ? amt.multiply(new BigDecimal("100")).divide(totalExpense, 1, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("categoryId", entry.getKey());
            row.put("categoryName", cat != null ? cat.getName() : "未分类");
            row.put("categoryIcon", cat != null ? cat.getIcon() : "📦");
            row.put("amount", amt);
            row.put("percent", pct);
            categoryStats.add(row);
        }
        categoryStats.sort((a, b) -> ((BigDecimal) b.get("amount")).compareTo((BigDecimal) a.get("amount")));

        List<Map<String, Object>> topMerchants = merchantAmt.entrySet().stream()
                .sorted((a, b) -> b.getValue().compareTo(a.getValue()))
                .limit(10)
                .map(en -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("merchant", en.getKey());
                    m.put("amount", en.getValue().setScale(2, RoundingMode.HALF_UP));
                    m.put("count", merchantCount.getOrDefault(en.getKey(), 0));
                    return m;
                })
                .toList();

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("month", ym.toString());
        res.put("totalIncome", totalIncome);
        res.put("totalExpense", totalExpense);
        res.put("balance", balance);
        res.put("savingsRate", savingsRate);
        res.put("expenseByCategory", categoryStats);
        res.put("topMerchants", topMerchants);
        return res;
    }

    public List<Map<String, Object>> trendReport(int months) {
        int safeMonths = Math.min(36, Math.max(1, months));
        YearMonth end = YearMonth.now();
        YearMonth start = end.minusMonths(safeMonths - 1L);

        List<LedgerEntry> entries = entryMapper.selectList(
                Wrappers.<LedgerEntry>lambdaQuery()
                        .ne(LedgerEntry::getEntryType, "TRANSFER")
                        .ge(LedgerEntry::getEntryDate, start.atDay(1))
                        .le(LedgerEntry::getEntryDate, end.atEndOfMonth()));

        Map<String, BigDecimal> incomeMap = new HashMap<>();
        Map<String, BigDecimal> expenseMap = new HashMap<>();
        for (LedgerEntry e : entries) {
            String m = YearMonth.from(e.getEntryDate()).toString();
            BigDecimal amt = safeMoney(e.getAmount());
            if ("INCOME".equals(e.getEntryType())) {
                incomeMap.merge(m, amt, BigDecimal::add);
            } else if ("EXPENSE".equals(e.getEntryType())) {
                expenseMap.merge(m, amt, BigDecimal::add);
            }
        }

        List<Map<String, Object>> series = new ArrayList<>();
        for (int i = 0; i < safeMonths; i++) {
            String m = start.plusMonths(i).toString();
            BigDecimal inc = incomeMap.getOrDefault(m, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
            BigDecimal exp = expenseMap.getOrDefault(m, BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
            Map<String, Object> point = new LinkedHashMap<>();
            point.put("month", m);
            point.put("income", inc);
            point.put("expense", exp);
            point.put("balance", inc.subtract(exp));
            series.add(point);
        }
        return series;
    }

    public byte[] exportAnnualCsv(Integer yearParam) {
        int year = yearParam != null ? yearParam : LocalDate.now().getYear();
        LocalDate from = LocalDate.of(year, 1, 1);
        LocalDate to = LocalDate.of(year, 12, 31);

        List<LedgerEntry> entries = entryMapper.selectList(
                Wrappers.<LedgerEntry>lambdaQuery()
                        .ge(LedgerEntry::getEntryDate, from)
                        .le(LedgerEntry::getEntryDate, to)
                        .orderByAsc(LedgerEntry::getEntryDate)
                        .orderByAsc(LedgerEntry::getId));

        Map<Long, LedgerAccount> accMap = new HashMap<>();
        for (LedgerAccount a : accountMapper.selectList(null)) accMap.put(a.getId(), a);
        Map<Long, LedgerCategory> catMap = new HashMap<>();
        for (LedgerCategory c : categoryMapper.selectList(null)) catMap.put(c.getId(), c);

        StringBuilder sb = new StringBuilder();
        sb.append('\uFEFF'); // UTF-8 BOM
        sb.append("日期,时间,类型,分类,账户,转入账户,金额,商户,备注,标签,来源\n");
        for (LedgerEntry e : entries) {
            LedgerAccount acc = accMap.get(e.getAccountId());
            LedgerAccount toAcc = e.getToAccountId() == null ? null : accMap.get(e.getToAccountId());
            LedgerCategory cat = e.getCategoryId() == null ? null : catMap.get(e.getCategoryId());
            sb.append(csvCell(e.getEntryDate().toString())).append(',')
              .append(csvCell(e.getEntryTime())).append(',')
              .append(csvCell(e.getEntryType())).append(',')
              .append(csvCell(cat != null ? cat.getName() : "")).append(',')
              .append(csvCell(acc != null ? acc.getName() : "")).append(',')
              .append(csvCell(toAcc != null ? toAcc.getName() : "")).append(',')
              .append(safeMoney(e.getAmount()).toPlainString()).append(',')
              .append(csvCell(e.getMerchant())).append(',')
              .append(csvCell(e.getNote())).append(',')
              .append(csvCell(e.getTags())).append(',')
              .append(csvCell(e.getSource())).append('\n');
        }
        return sb.toString().getBytes(StandardCharsets.UTF_8);
    }

    private String csvCell(String val) {
        if (val == null) return "";
        String s = val.replace("\"", "\"\"");
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s + "\"";
        }
        return s;
    }

    private YearMonth parseMonthOrCurrent(String monthStr) {
        if (monthStr == null || monthStr.isBlank()) return YearMonth.now();
        try {
            return YearMonth.parse(monthStr.trim());
        } catch (Exception ex) {
            throw new IllegalArgumentException("月份格式应为 yyyy-MM");
        }
    }

    private YearMonth parseMonthOrThrow(String monthStr, String msg) {
        if (monthStr == null || monthStr.isBlank()) throw new IllegalArgumentException(msg);
        try {
            return YearMonth.parse(monthStr.trim());
        } catch (Exception ex) {
            throw new IllegalArgumentException("月份格式应为 yyyy-MM");
        }
    }

    private BigDecimal safeMoney(BigDecimal v) {
        return v == null ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP) : v.setScale(2, RoundingMode.HALF_UP);
    }

    public record CategoryBudgetItem(Long categoryId, BigDecimal amount) {}
    public record SaveBudgetsRequest(String month, BigDecimal totalAmount, List<CategoryBudgetItem> items) {}
}
