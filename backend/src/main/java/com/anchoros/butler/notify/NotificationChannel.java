package com.anchoros.butler.notify;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;

/**
 * 外部推送渠道配置（可扩展多渠道，首批实现 FEISHU 与 EMAIL）。
 */
@TableName("notification_channels")
public class NotificationChannel {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String channelType; // FEISHU | EMAIL | (预留扩展: WECOM | BARK | WEBHOOK)
    private String name;
    private boolean enabled = true;
    private boolean dailyBriefingEnabled = true;
    private String briefingTime = "08:30"; // HH:mm
    private boolean alertPushEnabled = true;
    private String configJson; // 渠道专属 JSON 配置
    private Instant lastSentAt;
    private String lastStatus; // SUCCESS | FAILED | DRY_RUN
    private String lastError;
    private Instant createdAt;
    private Instant updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getChannelType() {
        return channelType;
    }

    public void setChannelType(String channelType) {
        this.channelType = channelType;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void setEnabled(boolean enabled) {
        this.enabled = enabled;
    }

    public boolean isDailyBriefingEnabled() {
        return dailyBriefingEnabled;
    }

    public void setDailyBriefingEnabled(boolean dailyBriefingEnabled) {
        this.dailyBriefingEnabled = dailyBriefingEnabled;
    }

    public String getBriefingTime() {
        return briefingTime;
    }

    public void setBriefingTime(String briefingTime) {
        this.briefingTime = briefingTime;
    }

    public boolean isAlertPushEnabled() {
        return alertPushEnabled;
    }

    public void setAlertPushEnabled(boolean alertPushEnabled) {
        this.alertPushEnabled = alertPushEnabled;
    }

    public String getConfigJson() {
        return configJson;
    }

    public void setConfigJson(String configJson) {
        this.configJson = configJson;
    }

    public Instant getLastSentAt() {
        return lastSentAt;
    }

    public void setLastSentAt(Instant lastSentAt) {
        this.lastSentAt = lastSentAt;
    }

    public String getLastStatus() {
        return lastStatus;
    }

    public void setLastStatus(String lastStatus) {
        this.lastStatus = lastStatus;
    }

    public String getLastError() {
        return lastError;
    }

    public void setLastError(String lastError) {
        this.lastError = lastError;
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
