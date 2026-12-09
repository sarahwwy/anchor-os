package com.anchoros.butler.notify;

import com.anchoros.butler.ButlerAlert;
import com.anchoros.butler.ButlerService;
import com.anchoros.common.ResourceNotFoundException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * 外部推送调度与渠道管理服务。
 * 通过注入全部 NotificationSender Bean 自动支持多渠道扩展，首批开放 FEISHU 与 EMAIL。
 */
@Service
public class NotificationService {

    private static final String SECRET_MASK = "******";
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");

    private final NotificationChannelMapper channelMapper;
    private final NotificationLogMapper logMapper;
    private final ButlerService butlerService;
    private final ObjectMapper objectMapper;
    private final Map<String, NotificationSender> sendersByType;
    private final Map<String, LocalDate> dailySentGuard = new ConcurrentHashMap<>();

    public NotificationService(
            NotificationChannelMapper channelMapper,
            NotificationLogMapper logMapper,
            ButlerService butlerService,
            ObjectMapper objectMapper,
            List<NotificationSender> senders
    ) {
        this.channelMapper = channelMapper;
        this.logMapper = logMapper;
        this.butlerService = butlerService;
        this.objectMapper = objectMapper;
        this.sendersByType = senders.stream()
                .collect(Collectors.toMap(s -> s.channelType().toUpperCase(), s -> s, (a, b) -> a));
    }

    public record ChannelTypeDescriptor(String type, String name, String description, boolean available) {}

    public record ChannelView(
            Long id,
            String channelType,
            String name,
            boolean enabled,
            boolean dailyBriefingEnabled,
            String briefingTime,
            boolean alertPushEnabled,
            Map<String, Object> config,
            Instant lastSentAt,
            String lastStatus,
            String lastError
    ) {}

    public List<ChannelTypeDescriptor> listSupportedTypes() {
        List<ChannelTypeDescriptor> list = new ArrayList<>();
        for (NotificationSender sender : sendersByType.values()) {
            list.add(new ChannelTypeDescriptor(sender.channelType(), sender.displayName(), sender.description(), true));
        }
        // 预留扩展渠道占位说明（实现 NotificationSender 即可即插即用）
        list.add(new ChannelTypeDescriptor("WECOM", "企业微信机器人", "预留扩展渠道（后续接入企业微信 Webhook）", false));
        list.add(new ChannelTypeDescriptor("BARK", "iPhone Bark 强提醒", "预留扩展渠道（后续接入 iOS Bark 推送）", false));
        list.add(new ChannelTypeDescriptor("WEBHOOK", "通用自定义 Webhook", "预留扩展渠道（自定义 JSON POST 回调）", false));
        return list;
    }

    public List<ChannelView> listChannels() {
        List<NotificationChannel> all = channelMapper.selectList(
                new LambdaQueryWrapper<NotificationChannel>().orderByDesc(NotificationChannel::getId)
        );
        return all.stream().map(this::toMaskedView).toList();
    }

    @Transactional
    public ChannelView createChannel(
            String channelType,
            String name,
            Boolean enabled,
            Boolean dailyBriefingEnabled,
            String briefingTime,
            Boolean alertPushEnabled,
            Map<String, Object> config
    ) {
        String normType = channelType != null ? channelType.trim().toUpperCase() : "";
        if (!sendersByType.containsKey(normType)) {
            throw new IllegalArgumentException("暂不支持该推送渠道类型: " + channelType);
        }
        NotificationChannel ch = new NotificationChannel();
        ch.setChannelType(normType);
        ch.setName(name.trim());
        ch.setEnabled(enabled == null || enabled);
        ch.setDailyBriefingEnabled(dailyBriefingEnabled == null || dailyBriefingEnabled);
        ch.setBriefingTime(validTimeOrDefault(briefingTime));
        ch.setAlertPushEnabled(alertPushEnabled == null || alertPushEnabled);
        ch.setConfigJson(writeJson(config != null ? config : Map.of()));
        Instant now = Instant.now();
        ch.setCreatedAt(now);
        ch.setUpdatedAt(now);
        channelMapper.insert(ch);
        return toMaskedView(ch);
    }

    @Transactional
    public ChannelView updateChannel(
            Long id,
            String name,
            Boolean enabled,
            Boolean dailyBriefingEnabled,
            String briefingTime,
            Boolean alertPushEnabled,
            Map<String, Object> incomingConfig
    ) {
        NotificationChannel ch = channelMapper.selectById(id);
        if (ch == null) {
            throw new ResourceNotFoundException("未找到推送渠道: " + id);
        }
        if (name != null && !name.isBlank()) ch.setName(name.trim());
        if (enabled != null) ch.setEnabled(enabled);
        if (dailyBriefingEnabled != null) ch.setDailyBriefingEnabled(dailyBriefingEnabled);
        if (briefingTime != null) ch.setBriefingTime(validTimeOrDefault(briefingTime));
        if (alertPushEnabled != null) ch.setAlertPushEnabled(alertPushEnabled);
        if (incomingConfig != null) {
            Map<String, Object> existingCfg = readJson(ch.getConfigJson());
            Map<String, Object> merged = new LinkedHashMap<>(incomingConfig);
            // 保留未修改的脱敏密钥/授权码
            for (String secretKey : List.of("password", "secret")) {
                Object val = merged.get(secretKey);
                if (val == null || SECRET_MASK.equals(String.valueOf(val)) || String.valueOf(val).isBlank()) {
                    if (existingCfg.containsKey(secretKey)) {
                        merged.put(secretKey, existingCfg.get(secretKey));
                    }
                }
            }
            ch.setConfigJson(writeJson(merged));
        }
        ch.setUpdatedAt(Instant.now());
        channelMapper.updateById(ch);
        return toMaskedView(ch);
    }

    @Transactional
    public void deleteChannel(Long id) {
        if (channelMapper.deleteById(id) == 0) {
            throw new ResourceNotFoundException("未找到推送渠道: " + id);
        }
    }

    @Transactional
    public NotificationLog sendTest(Long channelId, boolean dryRun) {
        NotificationChannel ch = channelMapper.selectById(channelId);
        if (ch == null) {
            throw new ResourceNotFoundException("未找到推送渠道: " + channelId);
        }
        String title = "AnchorOS 个人管家 · 推送通道连通测试";
        String body = "你好！这是一条来自 **AnchorOS 锚点个人管家** 的测试消息。\n"
                + "- 渠道名称：" + ch.getName() + "\n"
                + "- 每日晨报时间：" + ch.getBriefingTime() + "\n"
                + "- 发送时间：" + LocalDate.now() + " " + LocalTime.now().format(HH_MM);
        return dispatch(ch, "TEST", title, body, dryRun);
    }

    @Transactional
    public List<NotificationLog> pushDailyBriefingNow(boolean dryRun) {
        List<NotificationChannel> channels = channelMapper.selectList(
                new LambdaQueryWrapper<NotificationChannel>()
                        .eq(NotificationChannel::isEnabled, true)
                        .eq(NotificationChannel::isDailyBriefingEnabled, true)
        );
        if (channels.isEmpty()) {
            return List.of();
        }
        ButlerService.DailyBriefing briefing = butlerService.getDailyBriefing();
        String title = "AnchorOS 今日管家晨报 · " + briefing.date();
        String body = formatBriefingMarkdown(briefing);

        List<NotificationLog> logs = new ArrayList<>();
        for (NotificationChannel ch : channels) {
            logs.add(dispatch(ch, "DAILY_BRIEFING", title, body, dryRun));
        }
        return logs;
    }

    /**
     * 每分钟检查是否有渠道命中预设的每日晨报推送时间（HH:mm），每渠道每日最多推送一次。
     */
    @Scheduled(cron = "0 * * * * *")
    public void scheduledDailyBriefingDispatch() {
        String nowHm = LocalTime.now().format(HH_MM);
        LocalDate today = LocalDate.now();
        List<NotificationChannel> channels = channelMapper.selectList(
                new LambdaQueryWrapper<NotificationChannel>()
                        .eq(NotificationChannel::isEnabled, true)
                        .eq(NotificationChannel::isDailyBriefingEnabled, true)
                        .eq(NotificationChannel::getBriefingTime, nowHm)
        );
        if (channels.isEmpty()) return;

        ButlerService.DailyBriefing briefing = butlerService.getDailyBriefing();
        String title = "AnchorOS 今日管家晨报 · " + briefing.date();
        String body = formatBriefingMarkdown(briefing);

        for (NotificationChannel ch : channels) {
            String guardKey = ch.getId() + "_" + nowHm;
            if (today.equals(dailySentGuard.get(guardKey))) {
                continue;
            }
            dailySentGuard.put(guardKey, today);
            dispatch(ch, "DAILY_BRIEFING", title, body, false);
        }
    }

    public List<NotificationLog> listRecentLogs() {
        return logMapper.selectList(
                new LambdaQueryWrapper<NotificationLog>()
                        .orderByDesc(NotificationLog::getSentAt)
                        .orderByDesc(NotificationLog::getId)
                        .last("LIMIT 30")
        );
    }

    private NotificationLog dispatch(NotificationChannel ch, String eventType, String title, String body, boolean dryRun) {
        NotificationSender sender = sendersByType.get(ch.getChannelType().toUpperCase());
        NotificationSender.SendOutcome outcome = sender == null
                ? NotificationSender.SendOutcome.fail("未找到对应渠道实现: " + ch.getChannelType())
                : sender.send(readJson(ch.getConfigJson()), title, body, dryRun);

        Instant now = Instant.now();
        ch.setLastSentAt(now);
        ch.setLastStatus(outcome.status());
        ch.setLastError(outcome.success() ? null : outcome.detail());
        ch.setUpdatedAt(now);
        channelMapper.updateById(ch);

        NotificationLog log = new NotificationLog();
        log.setChannelId(ch.getId());
        log.setChannelType(ch.getChannelType());
        log.setChannelName(ch.getName());
        log.setEventType(eventType);
        log.setTitle(title);
        log.setContent(body.length() > 2900 ? body.substring(0, 2900) : body);
        log.setStatus(outcome.status());
        log.setDetail(outcome.detail());
        log.setSentAt(now);
        logMapper.insert(log);
        return log;
    }

    private String formatBriefingMarkdown(ButlerService.DailyBriefing b) {
        StringBuilder sb = new StringBuilder();
        sb.append(b.greeting()).append("\n\n");
        sb.append("【当前唯一主线】").append(b.mainlineTitle())
                .append("（第 ").append(b.mainlineDays()).append(" 天 · 里程碑 ").append(b.milestonePercent()).append("%）\n");
        sb.append("【今日推进】已完成 ").append(b.todayTasksDone()).append("/").append(b.todayTasksTotal()).append(" 项任务");
        if (b.totalMedDosesToday() > 0) {
            sb.append(" ｜ 今日待服药 ").append(b.pendingMedDosesToday()).append("/").append(b.totalMedDosesToday()).append(" 次");
        }
        sb.append(" ｜ 7日内提醒 ").append(b.dueRemindersCount()).append(" 条\n");

        if (!b.careTips().isEmpty()) {
            sb.append("\n【管家贴士】\n");
            for (String tip : b.careTips()) {
                sb.append("- ").append(tip).append("\n");
            }
        }
        if (!b.alerts().isEmpty()) {
            sb.append("\n【需关注事项】\n");
            for (ButlerAlert a : b.alerts().stream().limit(5).toList()) {
                sb.append("- ").append(a.getTitle()).append("\n");
            }
        }
        return sb.toString();
    }

    private ChannelView toMaskedView(NotificationChannel ch) {
        Map<String, Object> raw = readJson(ch.getConfigJson());
        Map<String, Object> masked = new LinkedHashMap<>(raw);
        for (String key : List.of("password", "secret")) {
            Object val = masked.get(key);
            if (val != null && !String.valueOf(val).isBlank()) {
                masked.put(key, SECRET_MASK);
            }
        }
        return new ChannelView(
                ch.getId(),
                ch.getChannelType(),
                ch.getName(),
                ch.isEnabled(),
                ch.isDailyBriefingEnabled(),
                ch.getBriefingTime(),
                ch.isAlertPushEnabled(),
                masked,
                ch.getLastSentAt(),
                ch.getLastStatus(),
                ch.getLastError()
        );
    }

    private String validTimeOrDefault(String t) {
        if (t != null && t.trim().matches("\\d{2}:\\d{2}")) {
            return t.trim();
        }
        return "08:30";
    }

    private Map<String, Object> readJson(String json) {
        if (json == null || json.isBlank()) return new LinkedHashMap<>();
        try {
            return objectMapper.readValue(json, new TypeReference<>() {});
        } catch (Exception e) {
            return new LinkedHashMap<>();
        }
    }

    private String writeJson(Map<String, Object> map) {
        try {
            return objectMapper.writeValueAsString(map);
        } catch (Exception e) {
            return "{}";
        }
    }
}
