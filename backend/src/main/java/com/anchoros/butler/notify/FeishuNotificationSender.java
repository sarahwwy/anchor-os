package com.anchoros.butler.notify;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/**
 * 飞书自定义群机器人 Webhook 推送通道（支持交互式卡片与可选签名校验）。
 */
@Component
public class FeishuNotificationSender implements NotificationSender {

    private final ObjectMapper objectMapper;
    private final HttpClient httpClient;

    public FeishuNotificationSender(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(8))
                .build();
    }

    @Override
    public String channelType() {
        return "FEISHU";
    }

    @Override
    public String displayName() {
        return "飞书群机器人";
    }

    @Override
    public String description() {
        return "通过飞书群自定义机器人 Webhook 推送交互式简报卡片，支持签名校验";
    }

    @Override
    public SendOutcome send(Map<String, Object> config, String title, String markdownBody, boolean dryRun) {
        String webhookUrl = asString(config.get("webhookUrl"));
        String secret = asString(config.get("secret"));
        if (webhookUrl.isBlank()) {
            return SendOutcome.fail("未配置飞书 Webhook 地址");
        }
        if (!webhookUrl.startsWith("http://") && !webhookUrl.startsWith("https://")) {
            return SendOutcome.fail("飞书 Webhook 地址格式不正确");
        }
        if (dryRun) {
            return SendOutcome.dryRun("模拟投递飞书卡片成功（未发外网请求），目标：" + maskUrl(webhookUrl));
        }

        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            if (!secret.isBlank()) {
                long ts = Instant.now().getEpochSecond();
                payload.put("timestamp", String.valueOf(ts));
                payload.put("sign", computeFeishuSign(secret, ts));
            }
            payload.put("msg_type", "interactive");
            Map<String, Object> card = new LinkedHashMap<>();
            card.put("header", Map.of(
                    "title", Map.of("tag", "plain_text", "content", title),
                    "template", "blue"
            ));
            card.put("elements", List.of(
                    Map.of("tag", "markdown", "content", markdownBody)
            ));
            payload.put("card", card);

            String json = objectMapper.writeValueAsString(payload);
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(webhookUrl))
                    .timeout(Duration.ofSeconds(10))
                    .header("Content-Type", "application/json; charset=UTF-8")
                    .POST(HttpRequest.BodyPublishers.ofString(json, StandardCharsets.UTF_8))
                    .build();

            HttpResponse<String> resp = httpClient.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                return SendOutcome.fail("飞书接口返回 HTTP " + resp.statusCode());
            }
            JsonNode root = objectMapper.readTree(resp.body());
            int code = root.has("code") ? root.path("code").asInt(-1) : root.path("StatusCode").asInt(0);
            if (code != 0) {
                String msg = root.has("msg") ? root.path("msg").asText() : root.path("StatusMessage").asText("未知错误");
                return SendOutcome.fail("飞书返回错误(" + code + "): " + msg);
            }
            return SendOutcome.ok("飞书卡片推送成功");
        } catch (Exception e) {
            return SendOutcome.fail("飞书推送异常: " + e.getMessage());
        }
    }

    private String computeFeishuSign(String secret, long timestamp) throws Exception {
        String stringToSign = timestamp + "\n" + secret;
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(stringToSign.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        byte[] signData = mac.doFinal(new byte[]{});
        return Base64.getEncoder().encodeToString(signData);
    }

    private String maskUrl(String url) {
        if (url.length() <= 36) return url;
        return url.substring(0, 32) + "...";
    }

    private String asString(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }
}
