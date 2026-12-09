package com.anchoros.butler;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;

@TableName("butler_rule_logs")
public class ButlerRuleLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String triggerSource;
    private int rulesChecked;
    private int activeAlerts;
    private String summary;
    private Instant executedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getTriggerSource() { return triggerSource; }
    public void setTriggerSource(String triggerSource) { this.triggerSource = triggerSource; }

    public int getRulesChecked() { return rulesChecked; }
    public void setRulesChecked(int rulesChecked) { this.rulesChecked = rulesChecked; }

    public int getActiveAlerts() { return activeAlerts; }
    public void setActiveAlerts(int activeAlerts) { this.activeAlerts = activeAlerts; }

    public String getSummary() { return summary; }
    public void setSummary(String summary) { this.summary = summary; }

    public Instant getExecutedAt() { return executedAt; }
    public void setExecutedAt(Instant executedAt) { this.executedAt = executedAt; }
}
