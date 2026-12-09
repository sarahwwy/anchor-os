package com.anchoros.butler.ai;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;

/**
 * AI 个人管家外部大模型配置（兼容 OpenAI Chat Completions 协议）。
 */
@TableName("butler_ai_config")
public class ButlerAiConfig {

    @TableId(type = IdType.AUTO)
    private Long id;

    private boolean enabled;
    private String providerName = "DeepSeek";
    private String apiBaseUrl = "https://api.deepseek.com/v1";
    private String apiKey;
    private String modelName = "deepseek-chat";
    private boolean shareFinanceData = false;
    private Instant updatedAt;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getProviderName() { return providerName; }
    public void setProviderName(String providerName) { this.providerName = providerName; }
    public String getApiBaseUrl() { return apiBaseUrl; }
    public void setApiBaseUrl(String apiBaseUrl) { this.apiBaseUrl = apiBaseUrl; }
    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }
    public String getModelName() { return modelName; }
    public void setModelName(String modelName) { this.modelName = modelName; }
    public boolean isShareFinanceData() { return shareFinanceData; }
    public void setShareFinanceData(boolean shareFinanceData) { this.shareFinanceData = shareFinanceData; }
    public Instant getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(Instant updatedAt) { this.updatedAt = updatedAt; }
}
