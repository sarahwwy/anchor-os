package com.anchoros.finance;

import com.anchoros.common.ResourceNotFoundException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/**
 * 财务安全垫与固定订阅管理服务。
 */
@Service
public class FinanceService {

    private final AssetSnapshotMapper snapshotMapper;
    private final RecurringSubscriptionMapper subscriptionMapper;

    public FinanceService(
            AssetSnapshotMapper snapshotMapper,
            RecurringSubscriptionMapper subscriptionMapper
    ) {
        this.snapshotMapper = snapshotMapper;
        this.subscriptionMapper = subscriptionMapper;
    }

    public List<AssetSnapshot> listSnapshots() {
        return snapshotMapper.selectList(
                new LambdaQueryWrapper<AssetSnapshot>().orderByAsc(AssetSnapshot::getSnapshotMonth)
        );
    }

    @Transactional
    public AssetSnapshot saveSnapshot(
            String snapshotMonth,
            double cashAmount,
            double investmentAmount,
            double debtAmount,
            double monthlyExpense,
            String notes
    ) {
        String month = (snapshotMonth != null && snapshotMonth.matches("\\d{4}-\\d{2}"))
                ? snapshotMonth
                : YearMonth.now().toString();

        AssetSnapshot existing = snapshotMapper.selectOne(
                new LambdaQueryWrapper<AssetSnapshot>().eq(AssetSnapshot::getSnapshotMonth, month)
        );
        Instant now = Instant.now();
        if (existing != null) {
            existing.setCashAmount(Math.max(0, cashAmount));
            existing.setInvestmentAmount(Math.max(0, investmentAmount));
            existing.setDebtAmount(Math.max(0, debtAmount));
            existing.setMonthlyExpense(Math.max(0, monthlyExpense));
            existing.setNotes(trimOrNull(notes));
            existing.setUpdatedAt(now);
            snapshotMapper.updateById(existing);
            return existing;
        }

        AssetSnapshot s = new AssetSnapshot();
        s.setSnapshotMonth(month);
        s.setCashAmount(Math.max(0, cashAmount));
        s.setInvestmentAmount(Math.max(0, investmentAmount));
        s.setDebtAmount(Math.max(0, debtAmount));
        s.setMonthlyExpense(Math.max(0, monthlyExpense));
        s.setNotes(trimOrNull(notes));
        s.setCreatedAt(now);
        s.setUpdatedAt(now);
        snapshotMapper.insert(s);
        return s;
    }

    @Transactional
    public void deleteSnapshot(Long id) {
        if (snapshotMapper.selectById(id) == null) {
            throw new ResourceNotFoundException("资产快照不存在: " + id);
        }
        snapshotMapper.deleteById(id);
    }

    public List<RecurringSubscription> listSubscriptions() {
        return subscriptionMapper.selectList(
                new LambdaQueryWrapper<RecurringSubscription>()
                        .orderByDesc(RecurringSubscription::isActive)
                        .orderByAsc(RecurringSubscription::getNextBillingDate)
                        .orderByDesc(RecurringSubscription::getId)
        );
    }

    @Transactional
    public RecurringSubscription createSubscription(
            String name,
            String category,
            double amount,
            String billingCycle,
            LocalDate nextBillingDate,
            Boolean active,
            String notes
    ) {
        RecurringSubscription sub = new RecurringSubscription();
        applySubscriptionFields(sub, name, category, amount, billingCycle, nextBillingDate, active, notes);
        Instant now = Instant.now();
        sub.setCreatedAt(now);
        sub.setUpdatedAt(now);
        subscriptionMapper.insert(sub);
        return sub;
    }

    @Transactional
    public RecurringSubscription updateSubscription(
            Long id,
            String name,
            String category,
            double amount,
            String billingCycle,
            LocalDate nextBillingDate,
            Boolean active,
            String notes
    ) {
        RecurringSubscription sub = subscriptionMapper.selectById(id);
        if (sub == null) {
            throw new ResourceNotFoundException("订阅项不存在: " + id);
        }
        applySubscriptionFields(sub, name, category, amount, billingCycle, nextBillingDate, active, notes);
        sub.setUpdatedAt(Instant.now());
        subscriptionMapper.updateById(sub);
        return sub;
    }

    @Transactional
    public void deleteSubscription(Long id) {
        if (subscriptionMapper.selectById(id) == null) {
            throw new ResourceNotFoundException("订阅项不存在: " + id);
        }
        subscriptionMapper.deleteById(id);
    }

    private void applySubscriptionFields(
            RecurringSubscription sub,
            String name,
            String category,
            double amount,
            String billingCycle,
            LocalDate nextBillingDate,
            Boolean active,
            String notes
    ) {
        sub.setName(name.trim());
        sub.setCategory(trimOrNull(category) != null ? category.trim() : "工具");
        sub.setAmount(Math.max(0, amount));
        String cycle = billingCycle != null ? billingCycle.trim().toUpperCase() : "MONTHLY";
        sub.setBillingCycle("YEARLY".equals(cycle) ? "YEARLY" : "MONTHLY");
        sub.setNextBillingDate(nextBillingDate);
        sub.setActive(active == null || active);
        sub.setNotes(trimOrNull(notes));
    }

    private String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
