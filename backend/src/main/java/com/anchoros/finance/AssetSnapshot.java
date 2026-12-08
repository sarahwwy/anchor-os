package com.anchoros.finance;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;

/**
 * 月度资产快照（低摩擦个人财务安全垫，每月 3 分钟盘点净资产与自由跑道）。
 */
@TableName("asset_snapshots")
public class AssetSnapshot {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String snapshotMonth; // YYYY-MM
    private double cashAmount;
    private double investmentAmount;
    private double debtAmount;
    private double monthlyExpense;
    private String notes;
    private Instant createdAt;
    private Instant updatedAt;

    public double getNetWorth() {
        return cashAmount + investmentAmount - debtAmount;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getSnapshotMonth() {
        return snapshotMonth;
    }

    public void setSnapshotMonth(String snapshotMonth) {
        this.snapshotMonth = snapshotMonth;
    }

    public double getCashAmount() {
        return cashAmount;
    }

    public void setCashAmount(double cashAmount) {
        this.cashAmount = cashAmount;
    }

    public double getInvestmentAmount() {
        return investmentAmount;
    }

    public void setInvestmentAmount(double investmentAmount) {
        this.investmentAmount = investmentAmount;
    }

    public double getDebtAmount() {
        return debtAmount;
    }

    public void setDebtAmount(double debtAmount) {
        this.debtAmount = debtAmount;
    }

    public double getMonthlyExpense() {
        return monthlyExpense;
    }

    public void setMonthlyExpense(double monthlyExpense) {
        this.monthlyExpense = monthlyExpense;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
