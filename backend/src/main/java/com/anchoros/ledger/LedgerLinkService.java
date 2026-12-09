package com.anchoros.ledger;

import com.anchoros.common.ResourceNotFoundException;
import com.anchoros.finance.RecurringSubscription;
import com.anchoros.finance.RecurringSubscriptionMapper;
import com.anchoros.health.MedicalRecord;
import com.anchoros.health.MedicalRecordMapper;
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
public class LedgerLinkService {

    private final LedgerEntryMapper entryMapper;
    private final LedgerAccountMapper accountMapper;
    private final LedgerCategoryMapper categoryMapper;
    private final LedgerService ledgerService;
    private final MedicalRecordMapper medicalMapper;
    private final RecurringSubscriptionMapper subscriptionMapper;

    public LedgerLinkService(
            LedgerEntryMapper entryMapper,
            LedgerAccountMapper accountMapper,
            LedgerCategoryMapper categoryMapper,
            LedgerService ledgerService,
            MedicalRecordMapper medicalMapper,
            RecurringSubscriptionMapper subscriptionMapper
    ) {
        this.entryMapper = entryMapper;
        this.accountMapper = accountMapper;
        this.categoryMapper = categoryMapper;
        this.ledgerService = ledgerService;
        this.medicalMapper = medicalMapper;
        this.subscriptionMapper = subscriptionMapper;
    }

    @Transactional
    public Map<String, Object> syncFromMedical(Long recordId, Long accountId, boolean updateIfExists) {
        ledgerService.ensureBuiltinCategories();
        MedicalRecord rec = medicalMapper.selectById(recordId);
        if (rec == null) {
            throw new ResourceNotFoundException("就诊记录不存在: " + recordId);
        }
        if (rec.getCostAmount() == null || rec.getCostAmount() <= 0) {
            throw new IllegalArgumentException("该就诊记录没有有效花费金额");
        }
        BigDecimal amount = BigDecimal.valueOf(rec.getCostAmount()).setScale(2, RoundingMode.HALF_UP);
        String sourceRef = String.valueOf(recordId);

        LedgerEntry existing = entryMapper.selectOne(Wrappers.<LedgerEntry>lambdaQuery()
                .eq(LedgerEntry::getSource, "MEDICAL")
                .eq(LedgerEntry::getSourceRef, sourceRef));
        if (existing != null) {
            if (updateIfExists) {
                existing.setAmount(amount);
                existing.setEntryDate(rec.getVisitDate());
                existing.setMerchant(trimMax(rec.getHospital(), 80));
                existing.setNote(trimMax(buildMedicalNote(rec), 300));
                existing.setUpdatedAt(Instant.now());
                entryMapper.updateById(existing);
                return Map.of("entry", existing, "alreadySynced", true, "updated", true);
            }
            return Map.of("entry", existing, "alreadySynced", true, "updated", false);
        }

        LedgerAccount acc = resolveAccount(accountId);
        Long catId = findCategoryId("EXPENSE", "医疗");
        Instant now = Instant.now();

        LedgerEntry entry = new LedgerEntry();
        entry.setEntryType("EXPENSE");
        entry.setAmount(amount);
        entry.setEntryDate(rec.getVisitDate() != null ? rec.getVisitDate() : LocalDate.now());
        entry.setAccountId(acc.getId());
        entry.setCategoryId(catId);
        entry.setMerchant(trimMax(rec.getHospital(), 80));
        entry.setNote(trimMax(buildMedicalNote(rec), 300));
        entry.setSource("MEDICAL");
        entry.setSourceRef(sourceRef);
        entry.setCreatedAt(now);
        entry.setUpdatedAt(now);
        entryMapper.insert(entry);
        return Map.of("entry", entry, "alreadySynced", false, "updated", false);
    }

    @Transactional
    public Map<String, Object> confirmSubscription(Long subId, Long accountId) {
        ledgerService.ensureBuiltinCategories();
        RecurringSubscription sub = subscriptionMapper.selectById(subId);
        if (sub == null) {
            throw new ResourceNotFoundException("订阅不存在: " + subId);
        }
        if (sub.getAmount() <= 0) {
            throw new IllegalArgumentException("订阅金额必须大于 0");
        }
        LocalDate billingDate = sub.getNextBillingDate() != null ? sub.getNextBillingDate() : LocalDate.now();
        String sourceRef = subId + ":" + billingDate;

        LedgerEntry existing = entryMapper.selectOne(Wrappers.<LedgerEntry>lambdaQuery()
                .eq(LedgerEntry::getSource, "SUBSCRIPTION")
                .eq(LedgerEntry::getSourceRef, sourceRef));
        if (existing != null) {
            return Map.of("entry", existing, "alreadySynced", true, "nextBillingDate", sub.getNextBillingDate());
        }

        LedgerAccount acc = resolveAccount(accountId);
        Long catId = findCategoryId("EXPENSE", "订阅");
        Instant now = Instant.now();

        LedgerEntry entry = new LedgerEntry();
        entry.setEntryType("EXPENSE");
        entry.setAmount(BigDecimal.valueOf(sub.getAmount()).setScale(2, RoundingMode.HALF_UP));
        entry.setEntryDate(billingDate);
        entry.setAccountId(acc.getId());
        entry.setCategoryId(catId);
        entry.setMerchant(trimMax(sub.getName(), 80));
        entry.setNote(trimMax("固定订阅扣款" + (sub.getCategory() != null ? " · " + sub.getCategory() : ""), 300));
        entry.setSource("SUBSCRIPTION");
        entry.setSourceRef(sourceRef);
        entry.setCreatedAt(now);
        entry.setUpdatedAt(now);
        entryMapper.insert(entry);

        LocalDate nextDate = "YEARLY".equalsIgnoreCase(sub.getBillingCycle())
                ? billingDate.plusYears(1)
                : billingDate.plusMonths(1);
        sub.setNextBillingDate(nextDate);
        sub.setUpdatedAt(now);
        subscriptionMapper.updateById(sub);

        return Map.of("entry", entry, "alreadySynced", false, "nextBillingDate", nextDate);
    }

    public Map<String, Object> getRunwayExpense() {
        YearMonth cur = YearMonth.now();
        YearMonth start = cur.minusMonths(2);
        List<LedgerEntry> expenses = entryMapper.selectList(Wrappers.<LedgerEntry>lambdaQuery()
                .eq(LedgerEntry::getEntryType, "EXPENSE")
                .ge(LedgerEntry::getEntryDate, start.atDay(1))
                .le(LedgerEntry::getEntryDate, cur.atEndOfMonth()));

        if (expenses.isEmpty()) {
            Map<String, Object> empty = new LinkedHashMap<>();
            empty.put("hasLedgerData", false);
            empty.put("avgMonthlyExpense", null);
            empty.put("monthsCount", 0);
            return empty;
        }
        Set<YearMonth> activeMonths = new HashSet<>();
        BigDecimal total = BigDecimal.ZERO;
        for (LedgerEntry e : expenses) {
            total = total.add(e.getAmount());
            activeMonths.add(YearMonth.from(e.getEntryDate()));
        }
        int months = Math.max(1, activeMonths.size());
        BigDecimal avg = total.divide(BigDecimal.valueOf(months), 2, RoundingMode.HALF_UP);
        Map<String, Object> res = new LinkedHashMap<>();
        res.put("hasLedgerData", true);
        res.put("avgMonthlyExpense", avg);
        res.put("monthsCount", months);
        return res;
    }

    private LedgerAccount resolveAccount(Long accountId) {
        if (accountId != null) {
            LedgerAccount acc = accountMapper.selectById(accountId);
            if (acc != null && Boolean.TRUE.equals(acc.getActive())) {
                return acc;
            }
            throw new IllegalArgumentException("指定账户不存在或已停用");
        }
        List<LedgerAccount> active = accountMapper.selectList(Wrappers.<LedgerAccount>lambdaQuery()
                .eq(LedgerAccount::getActive, true)
                .orderByAsc(LedgerAccount::getSortOrder)
                .orderByAsc(LedgerAccount::getId)
                .last("LIMIT 1"));
        if (active.isEmpty()) {
            throw new IllegalArgumentException("请先创建一个记账账户再同步");
        }
        return active.getFirst();
    }

    private Long findCategoryId(String direction, String name) {
        LedgerCategory cat = categoryMapper.selectOne(Wrappers.<LedgerCategory>lambdaQuery()
                .eq(LedgerCategory::getDirection, direction)
                .eq(LedgerCategory::getName, name)
                .last("LIMIT 1"));
        if (cat != null) return cat.getId();
        LedgerCategory fallback = categoryMapper.selectOne(Wrappers.<LedgerCategory>lambdaQuery()
                .eq(LedgerCategory::getDirection, direction)
                .last("LIMIT 1"));
        return fallback != null ? fallback.getId() : null;
    }

    private String buildMedicalNote(MedicalRecord rec) {
        String d = rec.getDiseaseName() != null && !rec.getDiseaseName().isBlank()
                ? rec.getDiseaseName() : rec.getDiagnosis();
        return "就医支出" + (d != null && !d.isBlank() ? " · " + d : "");
    }

    private String trimMax(String s, int max) {
        if (s == null) return null;
        return s.length() > max ? s.substring(0, max) : s;
    }
}
