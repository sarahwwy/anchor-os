package com.anchoros.butler.notify;

import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Properties;

/**
 * SMTP 邮件推送通道（支持 QQ 邮箱 / 163 邮箱 / Gmail / 企业邮箱 SSL 或 STARTTLS 加密发送）。
 */
@Component
public class EmailNotificationSender implements NotificationSender {

    @Override
    public String channelType() {
        return "EMAIL";
    }

    @Override
    public String displayName() {
        return "SMTP 邮件推送";
    }

    @Override
    public String description() {
        return "通过 QQ / 163 / Gmail 等个人邮箱 SMTP 发送每日晨报与重要提醒邮件";
    }

    @Override
    public SendOutcome send(Map<String, Object> config, String title, String markdownBody, boolean dryRun) {
        String host = asString(config.get("smtpHost"));
        int port = asInt(config.get("smtpPort"), 465);
        boolean ssl = asBool(config.get("ssl"), port == 465);
        String username = asString(config.get("username"));
        String password = asString(config.get("password"));
        String fromEmail = asString(config.get("fromEmail"));
        if (fromEmail.isBlank()) fromEmail = username;
        String toEmail = asString(config.get("toEmail"));
        if (toEmail.isBlank()) toEmail = username;

        if (host.isBlank() || username.isBlank() || toEmail.isBlank()) {
            return SendOutcome.fail("请完整填写 SMTP 服务器、发件账号与收件邮箱");
        }
        if (dryRun) {
            return SendOutcome.dryRun("模拟发送邮件成功（未连外网 SMTP），收件人：" + toEmail);
        }
        if (password.isBlank()) {
            return SendOutcome.fail("未填写邮箱授权码 / SMTP 密码");
        }

        try {
            JavaMailSenderImpl sender = new JavaMailSenderImpl();
            sender.setHost(host);
            sender.setPort(port);
            sender.setUsername(username);
            sender.setPassword(password);
            sender.setDefaultEncoding(StandardCharsets.UTF_8.name());

            Properties props = sender.getJavaMailProperties();
            props.put("mail.transport.protocol", "smtp");
            props.put("mail.smtp.auth", "true");
            props.put("mail.smtp.connectiontimeout", "8000");
            props.put("mail.smtp.timeout", "10000");
            props.put("mail.smtp.writetimeout", "10000");
            if (ssl) {
                props.put("mail.smtp.ssl.enable", "true");
            } else {
                props.put("mail.smtp.starttls.enable", "true");
            }

            MimeMessage mime = sender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mime, false, StandardCharsets.UTF_8.name());
            helper.setFrom(fromEmail);
            helper.setTo(toEmail);
            helper.setSubject(title);
            helper.setText(renderHtml(title, markdownBody), true);

            sender.send(mime);
            return SendOutcome.ok("邮件已发送至 " + toEmail);
        } catch (Exception e) {
            return SendOutcome.fail("邮件发送失败: " + e.getMessage());
        }
    }

    private String renderHtml(String title, String body) {
        String escaped = body
                .replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\n", "<br/>");
        return """
                <div style="font-family:-apple-system,BlinkMacSystemFont,'PingFang SC','Microsoft YaHei',sans-serif;max-width:600px;margin:0 auto;padding:24px;color:#1f2329;background:#ffffff;border:1px solid #e5e6eb;border-radius:12px;">
                  <div style="font-size:12px;color:#245bdb;font-weight:600;margin-bottom:6px;">AnchorOS · 锚点个人管家</div>
                  <h2 style="margin:0 0 16px;font-size:18px;font-weight:600;">%s</h2>
                  <div style="font-size:14px;line-height:1.75;color:#4e5969;">%s</div>
                  <hr style="border:none;border-top:1px solid #f0f1f5;margin:20px 0 12px;"/>
                  <div style="font-size:12px;color:#86909c;">本邮件由你的本地 AnchorOS 个人管家自动发送。</div>
                </div>
                """.formatted(title.replace("<", "&lt;"), escaped);
    }

    private String asString(Object o) {
        return o == null ? "" : String.valueOf(o).trim();
    }

    private int asInt(Object o, int fallback) {
        if (o == null) return fallback;
        try {
            return Integer.parseInt(String.valueOf(o).trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private boolean asBool(Object o, boolean fallback) {
        if (o == null) return fallback;
        if (o instanceof Boolean b) return b;
        return Boolean.parseBoolean(String.valueOf(o));
    }
}
