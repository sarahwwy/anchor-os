package com.anchoros.health;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;

@TableName("health_standards")
public class HealthStandard {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String standardKey;
    private String name;
    private double targetValue;
    private String unit;
    private Instant updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Long getUserId() { return userId; }
    public void setUserId(Long userId) { this.userId = userId; }
    public String getStandardKey() { return standardKey; }
    public void setStandardKey(String standardKey) { this.standardKey = standardKey; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public double getTargetValue() { return targetValue; }
    public void setTargetValue(double targetValue) { this.targetValue = targetValue; }
    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
