package com.anchoros.health;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 结构化处方药与日常服药方案（药名、剂量、频次、怎么吃、提醒时间点与疗程起止日）。
 */
@TableName("medication_plans")
public class MedicationPlan {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long medicalRecordId; // 可选关联某次就医记录
    private String drugName; // 药名（如：头孢克肟分散片）
    private String dosage; // 每次剂量（如：1 片 / 10ml）
    private String frequency; // 频次（如：每日 2 次 / 每日 1 次 / 按需）
    private String timingNote; // 怎么吃/注意事项（如：饭后半小时温水送服，忌酒）
    private String remindTimes; // 逗号分隔提醒时刻（如：08:30,20:00）
    private LocalDate startDate;
    private LocalDate endDate; // 可选疗程结束日期
    private boolean active = true;
    private String notes;
    private BigDecimal stockQuantity;
    private String stockUnit;
    private BigDecimal dosePerIntake;
    private Integer refillThresholdDays;
    private LocalDate expiryDate;
    private LocalDate lastRefillAlertDate;
    private Instant createdAt;
    private Instant updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getMedicalRecordId() {
        return medicalRecordId;
    }

    public void setMedicalRecordId(Long medicalRecordId) {
        this.medicalRecordId = medicalRecordId;
    }

    public String getDrugName() {
        return drugName;
    }

    public void setDrugName(String drugName) {
        this.drugName = drugName;
    }

    public String getDosage() {
        return dosage;
    }

    public void setDosage(String dosage) {
        this.dosage = dosage;
    }

    public String getFrequency() {
        return frequency;
    }

    public void setFrequency(String frequency) {
        this.frequency = frequency;
    }

    public String getTimingNote() {
        return timingNote;
    }

    public void setTimingNote(String timingNote) {
        this.timingNote = timingNote;
    }

    public String getRemindTimes() {
        return remindTimes;
    }

    public void setRemindTimes(String remindTimes) {
        this.remindTimes = remindTimes;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return endDate;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public BigDecimal getStockQuantity() {
        return stockQuantity;
    }

    public void setStockQuantity(BigDecimal stockQuantity) {
        this.stockQuantity = stockQuantity;
    }

    public String getStockUnit() {
        return stockUnit;
    }

    public void setStockUnit(String stockUnit) {
        this.stockUnit = stockUnit;
    }

    public BigDecimal getDosePerIntake() {
        return dosePerIntake;
    }

    public void setDosePerIntake(BigDecimal dosePerIntake) {
        this.dosePerIntake = dosePerIntake;
    }

    public Integer getRefillThresholdDays() {
        return refillThresholdDays;
    }

    public void setRefillThresholdDays(Integer refillThresholdDays) {
        this.refillThresholdDays = refillThresholdDays;
    }

    public LocalDate getExpiryDate() {
        return expiryDate;
    }

    public void setExpiryDate(LocalDate expiryDate) {
        this.expiryDate = expiryDate;
    }

    public LocalDate getLastRefillAlertDate() {
        return lastRefillAlertDate;
    }

    public void setLastRefillAlertDate(LocalDate lastRefillAlertDate) {
        this.lastRefillAlertDate = lastRefillAlertDate;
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
