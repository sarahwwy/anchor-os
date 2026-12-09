package com.anchoros.health;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@TableName("health_indicators")
public class HealthIndicator {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String indicatorCode;
    private BigDecimal measureValue;
    private String unit;
    private LocalDate measureDate;
    private BigDecimal refLow;
    private BigDecimal refHigh;
    private Long recordId;
    private Long caseId;
    private String source; // MANUAL / CHECKUP / MEDICAL_RECORD
    private String batchLabel;
    private String notes;
    private Instant createdAt;
    private Instant updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getIndicatorCode() { return indicatorCode; }
    public void setIndicatorCode(String indicatorCode) { this.indicatorCode = indicatorCode; }

    public BigDecimal getMeasureValue() { return measureValue; }
    public void setMeasureValue(BigDecimal measureValue) { this.measureValue = measureValue; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public LocalDate getMeasureDate() { return measureDate; }
    public void setMeasureDate(LocalDate measureDate) { this.measureDate = measureDate; }

    public BigDecimal getRefLow() { return refLow; }
    public void setRefLow(BigDecimal refLow) { this.refLow = refLow; }

    public BigDecimal getRefHigh() { return refHigh; }
    public void setRefHigh(BigDecimal refHigh) { this.refHigh = refHigh; }

    public Long getRecordId() { return recordId; }
    public void setRecordId(Long recordId) { this.recordId = recordId; }

    public Long getCaseId() { return caseId; }
    public void setCaseId(Long caseId) { this.caseId = caseId; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public String getBatchLabel() { return batchLabel; }
    public void setBatchLabel(String batchLabel) { this.batchLabel = batchLabel; }

    public String getNotes() { return notes; }
    public void setNotes(String notes) { this.notes = notes; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }

    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
