package com.anchoros.admin;

import com.anchoros.auth.AuthUser;
import com.anchoros.auth.UserAccount;
import com.anchoros.auth.UserAccountMapper;
import com.anchoros.auth.UserContext;
import com.anchoros.butler.ButlerAlert;
import com.anchoros.butler.ButlerRuleConfig;
import com.anchoros.butler.ButlerRuleLog;
import com.anchoros.butler.ButlerService;
import com.anchoros.common.ResourceNotFoundException;
import com.anchoros.health.*;
import com.anchoros.ledger.LedgerCategory;
import com.anchoros.ledger.LedgerCategoryMapper;
import com.anchoros.ledger.LedgerEntryMapper;
import com.anchoros.life.*;
import com.anchoros.mainline.*;
import com.anchoros.reminder.PersonalReminderMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;

/**
 * Web 管理端核心服务：
 * 覆盖 6 大后台模块（系统管理 / 健康管理 / 收支分类 / 习惯模板 / 数据分析看板 / 智能联动）。
 */
@Service
public class AdminConsoleService {

    private final UserAccountMapper userMapper;
    private final SystemAnnouncementMapper announcementMapper;
    private final UserFeedbackMapper feedbackMapper;
    private final OperationLogMapper operationLogMapper;
    private final HabitTemplateMapper habitTemplateMapper;
    private final DailyHealthLogMapper dailyHealthLogMapper;
    private final HealthStandardMapper healthStandardMapper;
    private final LedgerCategoryMapper ledgerCategoryMapper;
    private final LedgerEntryMapper ledgerEntryMapper;
    private final HabitMapper habitMapper;
    private final HabitCheckinMapper habitCheckinMapper;
    private final FocusSessionMapper focusSessionMapper;
    private final FocusTaskMapper focusTaskMapper;
    private final PersonalGoalMapper personalGoalMapper;
    private final PersonalGoalTaskMapper personalGoalTaskMapper;
    private final PersonalItemMapper personalItemMapper;
    private final LoanRecordMapper loanRecordMapper;
    private final DiaryEntryMapper diaryEntryMapper;
    private final PersonalReminderMapper reminderMapper;
    private final ButlerService butlerService;

    public AdminConsoleService(
            UserAccountMapper userMapper,
            SystemAnnouncementMapper announcementMapper,
            UserFeedbackMapper feedbackMapper,
            OperationLogMapper operationLogMapper,
            HabitTemplateMapper habitTemplateMapper,
            DailyHealthLogMapper dailyHealthLogMapper,
            HealthStandardMapper healthStandardMapper,
            LedgerCategoryMapper ledgerCategoryMapper,
            LedgerEntryMapper ledgerEntryMapper,
            HabitMapper habitMapper,
            HabitCheckinMapper habitCheckinMapper,
            FocusSessionMapper focusSessionMapper,
            FocusTaskMapper focusTaskMapper,
            PersonalGoalMapper personalGoalMapper,
            PersonalGoalTaskMapper personalGoalTaskMapper,
            PersonalItemMapper personalItemMapper,
            LoanRecordMapper loanRecordMapper,
            DiaryEntryMapper diaryEntryMapper,
            PersonalReminderMapper reminderMapper,
            ButlerService butlerService
    ) {
        this.userMapper = userMapper;
        this.announcementMapper = announcementMapper;
        this.feedbackMapper = feedbackMapper;
        this.operationLogMapper = operationLogMapper;
        this.habitTemplateMapper = habitTemplateMapper;
        this.dailyHealthLogMapper = dailyHealthLogMapper;
        this.healthStandardMapper = healthStandardMapper;
        this.ledgerCategoryMapper = ledgerCategoryMapper;
        this.ledgerEntryMapper = ledgerEntryMapper;
        this.habitMapper = habitMapper;
        this.habitCheckinMapper = habitCheckinMapper;
        this.focusSessionMapper = focusSessionMapper;
        this.focusTaskMapper = focusTaskMapper;
        this.personalGoalMapper = personalGoalMapper;
        this.personalGoalTaskMapper = personalGoalTaskMapper;
        this.personalItemMapper = personalItemMapper;
        this.loanRecordMapper = loanRecordMapper;
        this.diaryEntryMapper = diaryEntryMapper;
        this.reminderMapper = reminderMapper;
        this.butlerService = butlerService;
    }

    // ==================== DTO Records ====================

    public record AnnouncementRequest(String title, String content, String level, String status, Boolean pinned) {}
    public record FeedbackCreateRequest(String content, String imageUrls) {}
    public record FeedbackReplyRequest(String replyContent, String status) {}
    public record HabitTemplateRequest(String name, String tag, String description, String icon, String recommendedFreq, Integer sortOrder, Boolean enabled) {}
    public record CategoryRequest(String name, String direction, String icon, Boolean active) {}
    public record StandardUpdateRequest(Double targetValue, String name, String unit) {}

    public record AdminHealthRecordView(
            Long id,
            Long userId,
            String username,
            String displayName,
            LocalDate logDate,
            Integer steps,
            Double sleepHours,
            Integer sleepQuality,
            Integer waterMl,
            Double weightKg,
            String dietNote,
            String dietImages,
            Instant updatedAt
    ) {}

    public record NameValue(String name, long value) {}
    public record DateValue(LocalDate date, long value) {}

    public record UserActivityAnalytics(
            long totalUsers,
            long enabledUsers,
            long adminUsers,
            long activeUsersInRange,
            long totalOpsInRange,
            List<NameValue> roleDistribution,
            List<DateValue> dailyNewUsers,
            List<DateValue> dailyActiveOps
    ) {}

    public record ModuleUsageAnalytics(
            String range,
            List<NameValue> operationRanking,
            List<NameValue> moduleDataCounts,
            List<DateValue> dailyOpsTrend
    ) {}

    public record HealthDailyPoint(
            LocalDate date,
            int avgSteps,
            double avgSleep,
            int avgWater,
            int recordCount
    ) {}

    public record HealthAnalytics(
            int days,
            long totalRecords,
            int avgSteps,
            double avgSleep,
            int avgWater,
            int stepsReachRate,
            int sleepReachRate,
            int waterReachRate,
            List<HealthDailyPoint> dailyTrend
    ) {}

    // ==================== 1. 系统公告 ====================

    @Transactional
    public List<SystemAnnouncement> listAnnouncementsAdmin(String keyword, String status) {
        ensureDefaultAnnouncements();
        LambdaQueryWrapper<SystemAnnouncement> q = new LambdaQueryWrapper<SystemAnnouncement>()
                .orderByDesc(SystemAnnouncement::isPinned)
                .orderByDesc(SystemAnnouncement::getId);
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            q.eq(SystemAnnouncement::getStatus, status.toUpperCase(Locale.ROOT));
        }
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            q.and(w -> w.like(SystemAnnouncement::getTitle, kw).or().like(SystemAnnouncement::getContent, kw));
        }
        return announcementMapper.selectList(q);
    }

    @Transactional
    public List<SystemAnnouncement> listPublishedAnnouncements() {
        ensureDefaultAnnouncements();
        return announcementMapper.selectList(
                new LambdaQueryWrapper<SystemAnnouncement>()
                        .eq(SystemAnnouncement::getStatus, "PUBLISHED")
                        .orderByDesc(SystemAnnouncement::isPinned)
                        .orderByDesc(SystemAnnouncement::getPublishedAt)
                        .orderByDesc(SystemAnnouncement::getId)
        );
    }

    @Transactional
    public SystemAnnouncement createAnnouncement(AnnouncementRequest req) {
        if (req == null || req.title() == null || req.title().isBlank() || req.content() == null || req.content().isBlank()) {
            throw new IllegalArgumentException("公告标题和内容不能为空");
        }
        Instant now = Instant.now();
        AuthUser u = UserContext.get();
        String status = normalizeAnnouncementStatus(req.status());
        SystemAnnouncement a = new SystemAnnouncement();
        a.setTitle(req.title().trim());
        a.setContent(req.content().trim());
        a.setLevel(normalizeAnnouncementLevel(req.level()));
        a.setStatus(status);
        a.setPinned(Boolean.TRUE.equals(req.pinned()));
        a.setAuthorName(u != null ? u.displayName() : "管理员");
        a.setPublishedAt("PUBLISHED".equals(status) ? now : null);
        a.setCreatedAt(now);
        a.setUpdatedAt(now);
        announcementMapper.insert(a);
        return a;
    }

    @Transactional
    public SystemAnnouncement updateAnnouncement(Long id, AnnouncementRequest req) {
        SystemAnnouncement a = announcementMapper.selectById(id);
        if (a == null) throw new ResourceNotFoundException("未找到系统公告: " + id);
        if (req.title() != null && !req.title().isBlank()) a.setTitle(req.title().trim());
        if (req.content() != null && !req.content().isBlank()) a.setContent(req.content().trim());
        if (req.level() != null) a.setLevel(normalizeAnnouncementLevel(req.level()));
        if (req.pinned() != null) a.setPinned(req.pinned());
        if (req.status() != null) {
            String next = normalizeAnnouncementStatus(req.status());
            a.setStatus(next);
            if ("PUBLISHED".equals(next) && a.getPublishedAt() == null) {
                a.setPublishedAt(Instant.now());
            }
        }
        a.setUpdatedAt(Instant.now());
        announcementMapper.updateById(a);
        return a;
    }

    @Transactional
    public void deleteAnnouncement(Long id) {
        if (announcementMapper.selectById(id) == null) throw new ResourceNotFoundException("未找到系统公告: " + id);
        announcementMapper.deleteById(id);
    }

    private void ensureDefaultAnnouncements() {
        if (announcementMapper.selectCount(null) > 0) return;
        Instant now = Instant.now();
        SystemAnnouncement welcome = new SystemAnnouncement();
        welcome.setTitle("欢迎使用 AnchorOS 个人综合管理平台");
        welcome.setContent("支持日常健康打卡、多目标子任务拆解、番茄专注、收支统计、习惯打卡、物品借还与随手日记，并已升级独立 Web 管理控制台与多用户隔离空间。");
        welcome.setLevel("IMPORTANT");
        welcome.setStatus("PUBLISHED");
        welcome.setPinned(true);
        welcome.setAuthorName("系统管理员");
        welcome.setPublishedAt(now);
        welcome.setCreatedAt(now);
        welcome.setUpdatedAt(now);
        announcementMapper.insert(welcome);
    }

    // ==================== 2. 意见反馈 ====================

    @Transactional
    public UserFeedback submitFeedback(FeedbackCreateRequest req) {
        if (req == null || req.content() == null || req.content().isBlank()) {
            throw new IllegalArgumentException("反馈内容不能为空");
        }
        AuthUser u = UserContext.get();
        Long uid = UserContext.currentUserId();
        String username = u != null ? u.username() : "local_user";
        Instant now = Instant.now();
        UserFeedback fb = new UserFeedback();
        fb.setUserId(uid);
        fb.setUsername(username);
        fb.setContent(req.content().trim());
        fb.setImageUrls(req.imageUrls() != null ? req.imageUrls().trim() : "");
        fb.setStatus("PENDING");
        fb.setCreatedAt(now);
        fb.setUpdatedAt(now);
        feedbackMapper.insert(fb);
        return fb;
    }

    public List<UserFeedback> listMyFeedbacks() {
        Long uid = UserContext.currentUserId();
        return feedbackMapper.selectList(
                new LambdaQueryWrapper<UserFeedback>()
                        .eq(UserFeedback::getUserId, uid)
                        .orderByDesc(UserFeedback::getId)
        );
    }

    public List<UserFeedback> listFeedbacksAdmin(String username, String status) {
        LambdaQueryWrapper<UserFeedback> q = new LambdaQueryWrapper<UserFeedback>()
                .orderByDesc(UserFeedback::getId);
        if (username != null && !username.isBlank()) {
            q.like(UserFeedback::getUsername, username.trim());
        }
        if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
            q.eq(UserFeedback::getStatus, status.toUpperCase(Locale.ROOT));
        }
        return feedbackMapper.selectList(q);
    }

    @Transactional
    public UserFeedback replyFeedback(Long id, FeedbackReplyRequest req) {
        UserFeedback fb = feedbackMapper.selectById(id);
        if (fb == null) throw new ResourceNotFoundException("未找到意见反馈: " + id);
        if (req == null || req.replyContent() == null || req.replyContent().isBlank()) {
            throw new IllegalArgumentException("回复内容不能为空");
        }
        AuthUser admin = UserContext.get();
        Instant now = Instant.now();
        fb.setReplyContent(req.replyContent().trim());
        fb.setRepliedAt(now);
        fb.setRepliedBy(admin != null ? admin.username() : "admin");
        fb.setStatus(req.status() != null && "PENDING".equalsIgnoreCase(req.status()) ? "PENDING" : "RESOLVED");
        fb.setUpdatedAt(now);
        feedbackMapper.updateById(fb);
        return fb;
    }

    @Transactional
    public void deleteFeedbacks(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return;
        feedbackMapper.deleteBatchIds(ids);
    }

    // ==================== 3. 操作日志 ====================

    public List<OperationLog> listOperationLogs(String module, String username, String keyword, int limit) {
        int cap = Math.clamp(limit <= 0 ? 100 : limit, 1, 500);
        LambdaQueryWrapper<OperationLog> q = new LambdaQueryWrapper<OperationLog>()
                .orderByDesc(OperationLog::getId)
                .last("LIMIT " + cap);
        if (module != null && !module.isBlank() && !"ALL".equalsIgnoreCase(module)) {
            q.eq(OperationLog::getModule, module.trim());
        }
        if (username != null && !username.isBlank()) {
            q.like(OperationLog::getUsername, username.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            q.and(w -> w.like(OperationLog::getPath, kw).or().like(OperationLog::getAction, kw).or().like(OperationLog::getDetail, kw));
        }
        return operationLogMapper.selectList(q);
    }

    // ==================== 4. 健康记录（全体用户）与全局健康标准 ====================

    public List<AdminHealthRecordView> listAllHealthRecords(String keyword, Long userId, LocalDate startDate, LocalDate endDate) {
        Map<Long, UserAccount> userMap = new HashMap<>();
        for (UserAccount u : userMapper.selectList(null)) {
            userMap.put(u.getId(), u);
        }

        LambdaQueryWrapper<DailyHealthLog> q = new LambdaQueryWrapper<DailyHealthLog>()
                .orderByDesc(DailyHealthLog::getLogDate)
                .orderByDesc(DailyHealthLog::getId);
        if (userId != null) q.eq(DailyHealthLog::getUserId, userId);
        if (startDate != null) q.ge(DailyHealthLog::getLogDate, startDate);
        if (endDate != null) q.le(DailyHealthLog::getLogDate, endDate);

        String kw = keyword != null ? keyword.trim().toLowerCase(Locale.ROOT) : "";
        List<AdminHealthRecordView> result = new ArrayList<>();
        for (DailyHealthLog row : dailyHealthLogMapper.selectList(q)) {
            UserAccount u = userMap.get(row.getUserId());
            String uname = u != null ? u.getUsername() : ("user#" + row.getUserId());
            String dname = u != null ? u.getDisplayName() : uname;
            if (!kw.isEmpty()) {
                boolean match = uname.toLowerCase(Locale.ROOT).contains(kw)
                        || dname.toLowerCase(Locale.ROOT).contains(kw)
                        || (row.getDietNote() != null && row.getDietNote().toLowerCase(Locale.ROOT).contains(kw));
                if (!match) continue;
            }
            result.add(new AdminHealthRecordView(
                    row.getId(), row.getUserId(), uname, dname,
                    row.getLogDate(), row.getSteps(), row.getSleepHours(),
                    row.getSleepQuality(), row.getWaterMl(), row.getWeightKg(),
                    row.getDietNote(), row.getDietImages(), row.getUpdatedAt()
            ));
        }
        return result;
    }

    @Transactional
    public void deleteHealthRecords(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return;
        dailyHealthLogMapper.deleteBatchIds(ids);
    }

    @Transactional
    public List<HealthStandard> listGlobalHealthStandards() {
        ensureGlobalHealthStandards();
        return healthStandardMapper.selectList(
                new LambdaQueryWrapper<HealthStandard>()
                        .eq(HealthStandard::getUserId, UserContext.DEFAULT_USER_ID)
                        .orderByAsc(HealthStandard::getId)
        );
    }

    @Transactional
    public HealthStandard updateGlobalHealthStandard(String key, StandardUpdateRequest req) {
        ensureGlobalHealthStandards();
        HealthStandard std = healthStandardMapper.selectOne(
                new LambdaQueryWrapper<HealthStandard>()
                        .eq(HealthStandard::getUserId, UserContext.DEFAULT_USER_ID)
                        .eq(HealthStandard::getStandardKey, key)
        );
        if (std == null) throw new ResourceNotFoundException("未找到健康标准项: " + key);
        if (req == null || req.targetValue() == null || req.targetValue() <= 0) {
            throw new IllegalArgumentException("标准值必须大于 0");
        }
        std.setTargetValue(req.targetValue());
        if (req.name() != null && !req.name().isBlank()) std.setName(req.name().trim());
        if (req.unit() != null && !req.unit().isBlank()) std.setUnit(req.unit().trim());
        std.setUpdatedAt(Instant.now());
        healthStandardMapper.updateById(std);
        return std;
    }

    private void ensureGlobalHealthStandards() {
        List<Object[]> defaults = List.of(
                new Object[]{"daily_steps", "每日步数目标", 8000.0, "步"},
                new Object[]{"sleep_duration", "每日睡眠时长", 7.5, "小时"},
                new Object[]{"daily_water", "每日饮水量", 2000.0, "ml"},
                new Object[]{"target_weight", "目标体重", 65.0, "kg"},
                new Object[]{"sleep_quality_pass", "睡眠质量达标分", 3.0, "分"}
        );
        Set<String> existing = new HashSet<>();
        for (HealthStandard s : healthStandardMapper.selectList(
                new LambdaQueryWrapper<HealthStandard>().eq(HealthStandard::getUserId, UserContext.DEFAULT_USER_ID))) {
            existing.add(s.getStandardKey());
        }
        Instant now = Instant.now();
        for (Object[] row : defaults) {
            String key = (String) row[0];
            if (existing.contains(key)) continue;
            HealthStandard s = new HealthStandard();
            s.setUserId(UserContext.DEFAULT_USER_ID);
            s.setStandardKey(key);
            s.setName((String) row[1]);
            s.setTargetValue((Double) row[2]);
            s.setUnit((String) row[3]);
            s.setUpdatedAt(now);
            healthStandardMapper.insert(s);
        }
    }

    // ==================== 5. 收支分类管理 ====================

    public List<LedgerCategory> listLedgerCategoriesAdmin(String keyword, String direction) {
        LambdaQueryWrapper<LedgerCategory> q = new LambdaQueryWrapper<LedgerCategory>()
                .orderByAsc(LedgerCategory::getDirection)
                .orderByAsc(LedgerCategory::getId);
        if (direction != null && !direction.isBlank() && !"ALL".equalsIgnoreCase(direction)) {
            q.eq(LedgerCategory::getDirection, direction.toUpperCase(Locale.ROOT));
        }
        if (keyword != null && !keyword.isBlank()) {
            q.like(LedgerCategory::getName, keyword.trim());
        }
        return ledgerCategoryMapper.selectList(q);
    }

    @Transactional
    public LedgerCategory createLedgerCategoryAdmin(CategoryRequest req) {
        if (req == null || req.name() == null || req.name().isBlank()) {
            throw new IllegalArgumentException("分类名称不能为空");
        }
        Instant now = Instant.now();
        LedgerCategory c = new LedgerCategory();
        c.setName(req.name().trim());
        c.setDirection("INCOME".equalsIgnoreCase(req.direction()) ? "INCOME" : "EXPENSE");
        c.setIcon(req.icon() != null && !req.icon().isBlank() ? req.icon().trim() : "🏷️");
        c.setBuiltin(false);
        c.setActive(req.active() == null || req.active());
        c.setCreatedAt(now);
        c.setUpdatedAt(now);
        ledgerCategoryMapper.insert(c);
        return c;
    }

    @Transactional
    public LedgerCategory updateLedgerCategoryAdmin(Long id, CategoryRequest req) {
        LedgerCategory c = ledgerCategoryMapper.selectById(id);
        if (c == null) throw new ResourceNotFoundException("未找到收支分类: " + id);
        if (req.name() != null && !req.name().isBlank()) c.setName(req.name().trim());
        if (req.direction() != null && !req.direction().isBlank()) {
            c.setDirection("INCOME".equalsIgnoreCase(req.direction()) ? "INCOME" : "EXPENSE");
        }
        if (req.icon() != null) c.setIcon(req.icon().trim());
        if (req.active() != null) c.setActive(req.active());
        c.setUpdatedAt(Instant.now());
        ledgerCategoryMapper.updateById(c);
        return c;
    }

    @Transactional
    public void deleteLedgerCategoriesAdmin(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return;
        ledgerCategoryMapper.deleteBatchIds(ids);
    }

    // ==================== 6. 习惯模板管理 ====================

    @Transactional
    public List<HabitTemplate> listHabitTemplatesAdmin(String keyword) {
        ensureDefaultHabitTemplates();
        LambdaQueryWrapper<HabitTemplate> q = new LambdaQueryWrapper<HabitTemplate>()
                .orderByAsc(HabitTemplate::getSortOrder)
                .orderByAsc(HabitTemplate::getId);
        if (keyword != null && !keyword.isBlank()) {
            String kw = keyword.trim();
            q.and(w -> w.like(HabitTemplate::getName, kw).or().like(HabitTemplate::getTag, kw));
        }
        return habitTemplateMapper.selectList(q);
    }

    @Transactional
    public List<HabitTemplate> listEnabledHabitTemplates() {
        ensureDefaultHabitTemplates();
        return habitTemplateMapper.selectList(
                new LambdaQueryWrapper<HabitTemplate>()
                        .eq(HabitTemplate::isEnabled, true)
                        .orderByAsc(HabitTemplate::getSortOrder)
                        .orderByAsc(HabitTemplate::getId)
        );
    }

    @Transactional
    public HabitTemplate createHabitTemplate(HabitTemplateRequest req) {
        if (req == null || req.name() == null || req.name().isBlank()) {
            throw new IllegalArgumentException("习惯模板名称不能为空");
        }
        Instant now = Instant.now();
        HabitTemplate t = new HabitTemplate();
        t.setName(req.name().trim());
        t.setTag(req.tag() != null && !req.tag().isBlank() ? req.tag().trim() : "健康");
        t.setDescription(req.description() != null ? req.description().trim() : "");
        t.setIcon(req.icon() != null && !req.icon().isBlank() ? req.icon().trim() : "⭐");
        t.setRecommendedFreq(req.recommendedFreq() != null && !req.recommendedFreq().isBlank() ? req.recommendedFreq().trim() : "每日");
        t.setSortOrder(req.sortOrder() != null ? req.sortOrder() : 0);
        t.setEnabled(req.enabled() == null || req.enabled());
        t.setCreatedAt(now);
        t.setUpdatedAt(now);
        habitTemplateMapper.insert(t);
        return t;
    }

    @Transactional
    public HabitTemplate updateHabitTemplate(Long id, HabitTemplateRequest req) {
        HabitTemplate t = habitTemplateMapper.selectById(id);
        if (t == null) throw new ResourceNotFoundException("未找到习惯模板: " + id);
        if (req.name() != null && !req.name().isBlank()) t.setName(req.name().trim());
        if (req.tag() != null) t.setTag(req.tag().trim());
        if (req.description() != null) t.setDescription(req.description().trim());
        if (req.icon() != null) t.setIcon(req.icon().trim());
        if (req.recommendedFreq() != null) t.setRecommendedFreq(req.recommendedFreq().trim());
        if (req.sortOrder() != null) t.setSortOrder(req.sortOrder());
        if (req.enabled() != null) t.setEnabled(req.enabled());
        t.setUpdatedAt(Instant.now());
        habitTemplateMapper.updateById(t);
        return t;
    }

    @Transactional
    public void deleteHabitTemplate(Long id) {
        if (habitTemplateMapper.selectById(id) == null) throw new ResourceNotFoundException("未找到习惯模板: " + id);
        habitTemplateMapper.deleteById(id);
    }

    private void ensureDefaultHabitTemplates() {
        if (habitTemplateMapper.selectCount(null) > 0) return;
        Instant now = Instant.now();
        Object[][] defaults = {
                {"每日饮水 2000ml", "健康", "保持身体代谢与专注力", "💧", "每日", 1},
                {"步行 8000 步", "运动", "饭后散步或通勤步行达标", "🚶", "每日", 2},
                {"阅读 30 分钟", "成长", "睡前远离手机，坚持纸质书或深度阅读", "📚", "每日", 3},
                {"23:30 前入睡", "作息", "稳定生物钟，提升深度睡眠比例", "🌙", "每日", 4},
                {"晚间 5 分钟复盘", "思维", "记录今日收获与明日最重要 1 件事", "📝", "每日", 5},
                {"肩颈拉伸 10 分钟", "健康", "缓解久坐办公疲劳", "🧘", "每日", 6}
        };
        for (Object[] r : defaults) {
            HabitTemplate t = new HabitTemplate();
            t.setName((String) r[0]);
            t.setTag((String) r[1]);
            t.setDescription((String) r[2]);
            t.setIcon((String) r[3]);
            t.setRecommendedFreq((String) r[4]);
            t.setSortOrder((Integer) r[5]);
            t.setEnabled(true);
            t.setCreatedAt(now);
            t.setUpdatedAt(now);
            habitTemplateMapper.insert(t);
        }
    }

    // ==================== 7. 数据分析看板（3 个可视化报表） ====================

    public UserActivityAnalytics getUserActivityAnalytics(int daysParam) {
        int days = Math.clamp(daysParam <= 0 ? 14 : daysParam, 7, 90);
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(days - 1L);
        Instant fromInstant = from.atStartOfDay(zone).toInstant();

        List<UserAccount> users = userMapper.selectList(null);
        long totalUsers = users.size();
        long enabledUsers = users.stream().filter(UserAccount::isEnabled).count();
        long adminUsers = users.stream().filter(u -> "ADMIN".equalsIgnoreCase(u.getRole())).count();

        Map<LocalDate, Long> newUsersByDay = initDateCounter(from, today);
        for (UserAccount u : users) {
            if (u.getCreatedAt() == null) continue;
            LocalDate d = u.getCreatedAt().atZone(zone).toLocalDate();
            if (newUsersByDay.containsKey(d)) {
                newUsersByDay.merge(d, 1L, Long::sum);
            }
        }

        List<OperationLog> logs = operationLogMapper.selectList(
                new LambdaQueryWrapper<OperationLog>().ge(OperationLog::getCreatedAt, fromInstant)
        );
        Set<Long> activeUserIds = new HashSet<>();
        Map<LocalDate, Long> opsByDay = initDateCounter(from, today);
        for (OperationLog l : logs) {
            if (l.getUserId() != null) activeUserIds.add(l.getUserId());
            if (l.getCreatedAt() != null) {
                LocalDate d = l.getCreatedAt().atZone(zone).toLocalDate();
                if (opsByDay.containsKey(d)) opsByDay.merge(d, 1L, Long::sum);
            }
        }

        List<NameValue> roleDist = List.of(
                new NameValue("普通用户", Math.max(0, totalUsers - adminUsers)),
                new NameValue("管理员", adminUsers)
        );
        return new UserActivityAnalytics(
                totalUsers, enabledUsers, adminUsers, activeUserIds.size(), logs.size(),
                roleDist,
                newUsersByDay.entrySet().stream().map(e -> new DateValue(e.getKey(), e.getValue())).toList(),
                opsByDay.entrySet().stream().map(e -> new DateValue(e.getKey(), e.getValue())).toList()
        );
    }

    public ModuleUsageAnalytics getModuleUsageAnalytics(String rangeParam) {
        String range = rangeParam == null ? "30d" : rangeParam.trim().toLowerCase(Locale.ROOT);
        int days = switch (range) {
            case "7d" -> 7;
            case "365d" -> 365;
            default -> {
                range = "30d";
                yield 30;
            }
        };
        ZoneId zone = ZoneId.systemDefault();
        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(days - 1L);
        Instant fromInstant = from.atStartOfDay(zone).toInstant();

        List<OperationLog> logs = operationLogMapper.selectList(
                new LambdaQueryWrapper<OperationLog>().ge(OperationLog::getCreatedAt, fromInstant)
        );
        Map<String, Long> moduleOps = new LinkedHashMap<>();
        int trendDays = Math.min(days, 30);
        LocalDate trendFrom = today.minusDays(trendDays - 1L);
        Map<LocalDate, Long> dailyTrend = initDateCounter(trendFrom, today);

        for (OperationLog l : logs) {
            moduleOps.merge(l.getModule() != null ? l.getModule() : "其他模块", 1L, Long::sum);
            if (l.getCreatedAt() != null) {
                LocalDate d = l.getCreatedAt().atZone(zone).toLocalDate();
                if (dailyTrend.containsKey(d)) dailyTrend.merge(d, 1L, Long::sum);
            }
        }

        List<NameValue> ranking = moduleOps.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .limit(10)
                .map(e -> new NameValue(e.getKey(), e.getValue()))
                .toList();

        List<NameValue> dataCounts = new ArrayList<>();
        addIfNonNegative(dataCounts, "收支记录", ledgerEntryMapper.selectCount(null));
        addIfNonNegative(dataCounts, "健康记录", dailyHealthLogMapper.selectCount(null));
        addIfNonNegative(dataCounts, "习惯打卡", habitCheckinMapper.selectCount(null));
        addIfNonNegative(dataCounts, "番茄钟", focusSessionMapper.selectCount(null));
        addIfNonNegative(dataCounts, "待办事项", focusTaskMapper.selectCount(null));
        addIfNonNegative(dataCounts, "目标任务", personalGoalTaskMapper.selectCount(null));
        addIfNonNegative(dataCounts, "物品清单", personalItemMapper.selectCount(null));
        addIfNonNegative(dataCounts, "习惯项目", habitMapper.selectCount(null));
        addIfNonNegative(dataCounts, "日记", diaryEntryMapper.selectCount(null));
        addIfNonNegative(dataCounts, "备忘录", reminderMapper.selectCount(null));
        addIfNonNegative(dataCounts, "目标管理", personalGoalMapper.selectCount(null));
        addIfNonNegative(dataCounts, "借还记录", loanRecordMapper.selectCount(null));
        addIfNonNegative(dataCounts, "意见反馈", feedbackMapper.selectCount(null));
        dataCounts.sort((a, b) -> Long.compare(b.value(), a.value()));

        return new ModuleUsageAnalytics(
                range,
                ranking,
                dataCounts,
                dailyTrend.entrySet().stream().map(e -> new DateValue(e.getKey(), e.getValue())).toList()
        );
    }

    public HealthAnalytics getHealthAnalytics(int daysParam) {
        int days = Math.clamp(daysParam <= 0 ? 14 : daysParam, 7, 90);
        ensureGlobalHealthStandards();
        Map<String, Double> stdMap = new HashMap<>();
        for (HealthStandard s : listGlobalHealthStandards()) {
            stdMap.put(s.getStandardKey(), s.getTargetValue());
        }
        double stepTarget = stdMap.getOrDefault("daily_steps", 8000.0);
        double sleepTarget = stdMap.getOrDefault("sleep_duration", 7.5);
        double waterTarget = stdMap.getOrDefault("daily_water", 2000.0);

        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(days - 1L);
        List<DailyHealthLog> logs = dailyHealthLogMapper.selectList(
                new LambdaQueryWrapper<DailyHealthLog>()
                        .ge(DailyHealthLog::getLogDate, from)
                        .le(DailyHealthLog::getLogDate, today)
                        .orderByAsc(DailyHealthLog::getLogDate)
        );

        List<Integer> steps = new ArrayList<>();
        List<Double> sleeps = new ArrayList<>();
        List<Integer> waters = new ArrayList<>();
        Map<LocalDate, List<DailyHealthLog>> byDate = new LinkedHashMap<>();
        for (LocalDate d = from; !d.isAfter(today); d = d.plusDays(1)) {
            byDate.put(d, new ArrayList<>());
        }
        for (DailyHealthLog row : logs) {
            if (row.getSteps() != null) steps.add(row.getSteps());
            if (row.getSleepHours() != null) sleeps.add(row.getSleepHours());
            if (row.getWaterMl() != null) waters.add(row.getWaterMl());
            byDate.computeIfAbsent(row.getLogDate(), k -> new ArrayList<>()).add(row);
        }

        int avgSteps = steps.isEmpty() ? 0 : (int) Math.round(steps.stream().mapToInt(Integer::intValue).average().orElse(0));
        double avgSleep = sleeps.isEmpty() ? 0.0 : Math.round(sleeps.stream().mapToDouble(Double::doubleValue).average().orElse(0) * 10.0) / 10.0;
        int avgWater = waters.isEmpty() ? 0 : (int) Math.round(waters.stream().mapToInt(Integer::intValue).average().orElse(0));

        int stepsReach = steps.isEmpty() ? 0 : (int) Math.round(steps.stream().filter(v -> v >= stepTarget).count() * 100.0 / steps.size());
        int sleepReach = sleeps.isEmpty() ? 0 : (int) Math.round(sleeps.stream().filter(v -> v >= sleepTarget).count() * 100.0 / sleeps.size());
        int waterReach = waters.isEmpty() ? 0 : (int) Math.round(waters.stream().filter(v -> v >= waterTarget).count() * 100.0 / waters.size());

        List<HealthDailyPoint> trend = new ArrayList<>();
        for (Map.Entry<LocalDate, List<DailyHealthLog>> e : byDate.entrySet()) {
            List<DailyHealthLog> dayLogs = e.getValue();
            int dSteps = (int) Math.round(dayLogs.stream().map(DailyHealthLog::getSteps).filter(Objects::nonNull).mapToInt(Integer::intValue).average().orElse(0));
            double dSleep = Math.round(dayLogs.stream().map(DailyHealthLog::getSleepHours).filter(Objects::nonNull).mapToDouble(Double::doubleValue).average().orElse(0) * 10.0) / 10.0;
            int dWater = (int) Math.round(dayLogs.stream().map(DailyHealthLog::getWaterMl).filter(Objects::nonNull).mapToInt(Integer::intValue).average().orElse(0));
            trend.add(new HealthDailyPoint(e.getKey(), dSteps, dSleep, dWater, dayLogs.size()));
        }

        return new HealthAnalytics(days, logs.size(), avgSteps, avgSleep, avgWater, stepsReach, sleepReach, waterReach, trend);
    }

    // ==================== 8. 智能联动规则代理 ====================

    public List<ButlerRuleConfig> listRulesAdmin() {
        return butlerService.listRuleConfigs();
    }

    public ButlerRuleConfig updateRuleAdmin(String ruleKey, ButlerService.UpdateRuleConfigRequest req) {
        return butlerService.updateRuleConfig(ruleKey, req);
    }

    public List<ButlerAlert> runPatrolAdmin() {
        return butlerService.runRulePatrol();
    }

    public List<ButlerRuleLog> listRuleLogsAdmin() {
        return butlerService.listRuleLogs();
    }

    // ==================== Helpers ====================

    private static Map<LocalDate, Long> initDateCounter(LocalDate from, LocalDate to) {
        Map<LocalDate, Long> map = new LinkedHashMap<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            map.put(d, 0L);
        }
        return map;
    }

    private static void addIfNonNegative(List<NameValue> list, String name, long count) {
        list.add(new NameValue(name, Math.max(0L, count)));
    }

    private static String normalizeAnnouncementLevel(String raw) {
        if (raw == null || raw.isBlank()) return "INFO";
        String u = raw.trim().toUpperCase(Locale.ROOT);
        return Set.of("INFO", "IMPORTANT", "MAINTENANCE").contains(u) ? u : "INFO";
    }

    private static String normalizeAnnouncementStatus(String raw) {
        if (raw == null || raw.isBlank()) return "PUBLISHED";
        String u = raw.trim().toUpperCase(Locale.ROOT);
        return Set.of("PUBLISHED", "DRAFT").contains(u) ? u : "PUBLISHED";
    }
}
