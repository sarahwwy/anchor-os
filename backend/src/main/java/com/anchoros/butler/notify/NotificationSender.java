package com.anchoros.butler.notify;

import java.util.Map;

/**
 * 可插拔外部推送渠道策略接口。
 * 新增企业微信 / Bark / 钉钉 / 自定义 Webhook 只需实现本接口并声明为 Spring Bean，无需改动调度与业务代码。
 */
public interface NotificationSender {

    String channelType();

    String displayName();

    String description();

    SendOutcome send(Map<String, Object> config, String title, String markdownBody, boolean dryRun);

    record SendOutcome(boolean success, String status, String detail) {
        public static SendOutcome ok(String detail) {
            return new SendOutcome(true, "SUCCESS", detail);
        }

        public static SendOutcome dryRun(String detail) {
            return new SendOutcome(true, "DRY_RUN", detail);
        }

        public static SendOutcome fail(String detail) {
            return new SendOutcome(false, "FAILED", detail);
        }
    }
}
