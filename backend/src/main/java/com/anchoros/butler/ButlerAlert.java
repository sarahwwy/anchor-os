package com.anchoros.butler;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;

/**
 * 个人管家规则巡检产生的跨领域主动预警与洞察条目（按 alertKey 去重，可一键忽略）。
 */
@TableName("butler_alerts")
public class ButlerAlert {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String alertKey;
    private String level = "INFO"; // INFO | WARNING | URGENT
    private String category = "GENERAL"; // HEALTH | MIND | FINANCE | LIFE | WORK | GENERAL
    private String title;
    private String detail;
    private String actionDomain; // hub | work | mind | health | finance | life | review | reminders
    private boolean dismissed = false;
    private Instant createdAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getAlertKey() {
        return alertKey;
    }

    public void setAlertKey(String alertKey) {
        this.alertKey = alertKey;
    }

    public String getLevel() {
        return level;
    }

    public void setLevel(String level) {
        this.level = level;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDetail() {
        return detail;
    }

    public void setDetail(String detail) {
        this.detail = detail;
    }

    public String getActionDomain() {
        return actionDomain;
    }

    public void setActionDomain(String actionDomain) {
        this.actionDomain = actionDomain;
    }

    public boolean isDismissed() {
        return dismissed;
    }

    public void setDismissed(boolean dismissed) {
        this.dismissed = dismissed;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
