package com.anchoros.health;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@TableName("medication_stock_logs")
public class MedicationStockLog {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long planId;
    private String changeType; // PURCHASE / CONSUME / ADJUST
    private BigDecimal quantity;
    private LocalDate logDate;
    private String note;
    private Long medicationLogId;
    private Instant createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public Long getPlanId() { return planId; }
    public void setPlanId(Long planId) { this.planId = planId; }

    public String getChangeType() { return changeType; }
    public void setChangeType(String changeType) { this.changeType = changeType; }

    public BigDecimal getQuantity() { return quantity; }
    public void setQuantity(BigDecimal quantity) { this.quantity = quantity; }

    public LocalDate getLogDate() { return logDate; }
    public void setLogDate(LocalDate logDate) { this.logDate = logDate; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public Long getMedicationLogId() { return medicationLogId; }
    public void setMedicationLogId(Long medicationLogId) { this.medicationLogId = medicationLogId; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
