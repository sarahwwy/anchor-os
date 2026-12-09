package com.anchoros.health;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.Instant;

@TableName("indicator_definitions")
public class IndicatorDefinition {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String code;
    private String name;
    private String unit;
    private String category;
    private BigDecimal defaultRefLow;
    private BigDecimal defaultRefHigh;
    private Boolean builtin;
    private Boolean active;
    private Instant createdAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getCode() { return code; }
    public void setCode(String code) { this.code = code; }

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getUnit() { return unit; }
    public void setUnit(String unit) { this.unit = unit; }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }

    public BigDecimal getDefaultRefLow() { return defaultRefLow; }
    public void setDefaultRefLow(BigDecimal defaultRefLow) { this.defaultRefLow = defaultRefLow; }

    public BigDecimal getDefaultRefHigh() { return defaultRefHigh; }
    public void setDefaultRefHigh(BigDecimal defaultRefHigh) { this.defaultRefHigh = defaultRefHigh; }

    public Boolean getBuiltin() { return builtin; }
    public void setBuiltin(Boolean builtin) { this.builtin = builtin; }

    public Boolean getActive() { return active; }
    public void setActive(Boolean active) { this.active = active; }

    public Instant getCreatedAt() { return createdAt; }
    public void setCreatedAt(Instant createdAt) { this.createdAt = createdAt; }
}
