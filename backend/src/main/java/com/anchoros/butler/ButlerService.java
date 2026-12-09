package com.anchoros.butler;

import com.anchoros.common.ResourceNotFoundException;
import com.anchoros.finance.AssetSnapshot;
import com.anchoros.finance.AssetSnapshotMapper;
import com.anchoros.finance.RecurringSubscription;
import com.anchoros.finance.RecurringSubscriptionMapper;
import com.anchoros.health.*;
import com.anchoros.inbox.Thought;
import com.anchoros.inbox.ThoughtMapper;
import com.anchoros.inbox.ThoughtStatus;
import com.anchoros.ledger.LedgerBudgetAndReportService;
import com.anchoros.life.*;
import com.anchoros.mainline.*;
import com.anchoros.reminder.PersonalReminder;
import com.anchoros.reminder.PersonalReminderMapper;
import com.anchoros.review.DailyReview;
import com.anchoros.review.DailyReviewMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * 个人管家核心引擎（L1 纯本地确定性规则）：
 * 1) 晨间/实时全局简报与温和管家贴士
 * 2) 定时 + 手动跨领域规则巡检（去重落库）
 * 3) 晚间一键复盘初稿自动汇总
 */
@Service
public class ButlerService {

    private final MainlineService mainlineService;
    private final FocusTaskMapper taskMapper;
    private final MilestoneStepMapper stepMapper;
    private final ThoughtMapper thoughtMapper;
    private final HealthService healthService;
    private final MedicalCaseMapper medicalCaseMapper;
    private final WorkoutLogMapper workoutMapper;
    private final HabitMapper habitMapper;
    private final HabitCheckinMapper checkinMapper;
    private final AssetSnapshotMapper snapshotMapper;
    private final RecurringSubscriptionMapper subscriptionMapper;
    private final PersonalReminderMapper reminderMapper;
    private final DailyReviewMapper reviewMapper;
    private final PersonalDocumentMapper documentMapper;
    private final ImportantPersonMapper personMapper;
    private final ButlerAlertMapper alertMapper;
    private final LedgerBudgetAndReportService ledgerBudgetService;
    private final MedicationPlanMapper medPlanMapper;
    private final HealthIndicatorMapper indicatorMapper;
    private final HealthIndicatorService indicatorService;

    public ButlerService(
            MainlineService mainlineService,
            FocusTaskMapper taskMapper,
            MilestoneStepMapper stepMapper,
            ThoughtMapper thoughtMapper,
            HealthService healthService,
            MedicalCaseMapper medicalCaseMapper,
            WorkoutLogMapper workoutMapper,
            HabitMapper habitMapper,
            HabitCheckinMapper checkinMapper,
            AssetSnapshotMapper snapshotMapper,
            RecurringSubscriptionMapper subscriptionMapper,
            PersonalReminderMapper reminderMapper,
            DailyReviewMapper reviewMapper,
            PersonalDocumentMapper documentMapper,
            ImportantPersonMapper personMapper,
            ButlerAlertMapper alertMapper,
            LedgerBudgetAndReportService ledgerBudgetService,
            MedicationPlanMapper medPlanMapper,
            HealthIndicatorMapper indicatorMapper,
            HealthIndicatorService indicatorService
    ) {
        this.mainlineService = mainlineService;
        this.taskMapper = taskMapper;
        this.stepMapper = stepMapper;
        this.thoughtMapper = thoughtMapper;
        this.healthService = healthService;
        this.medicalCaseMapper = medicalCaseMapper;
        this.workoutMapper = workoutMapper;
        this.habitMapper = habitMapper;
        this.checkinMapper = checkinMapper;
        this.snapshotMapper = snapshotMapper;
        this.subscriptionMapper = subscriptionMapper;
        this.reminderMapper = reminderMapper;
        this.reviewMapper = reviewMapper;
        this.documentMapper = documentMapper;
        this.personMapper = personMapper;
        this.alertMapper = alertMapper;
        this.ledgerBudgetService = ledgerBudgetService;
        this.medPlanMapper = medPlanMapper;
        this.indicatorMapper = indicatorMapper;
        this.indicatorService = indicatorService;
    }

    public record DailyBriefing(
            String greeting,
            LocalDate date,
            String mainlineTitle,
            long mainlineDays,
            int milestonePercent,
            long todayTasksDone,
            long todayTasksTotal,
            int activeMedicationsCount,
            int pendingMedDosesToday,
            int totalMedDosesToday,
            long dueRemindersCount,
            long upcomingFollowUpsCount,
            Double recentAvgEnergy,
            List<String> careTips,
            List<ButlerAlert> alerts
    ) {}

    public record EveningDraft(
            LocalDate date,
            int suggestedEnergy,
            String draftProgressNote,
            String draftDistractionNote,
            int completedTasksCount,
            int totalTasksCount,
            int takenDosesCount,
            int totalDosesCount,
            int habitsDoneCount,
            int totalHabitsCount,
            int todayWorkoutMinutes,
            long parkedThoughtsCount
    ) {}

    @Transactional
    public DailyBriefing getDailyBriefing() {
        LocalDate today = LocalDate.now();
        runRulePatrol();

        MainlineGoal goal = mainlineService.getOrCreateActiveGoal();
        long mainlineDays = Math.max(1, ChronoUnit.DAYS.between(goal.getStartDate(), today) + 1);
        long msTotal = stepMapper.selectCount(null);
        long msDone = stepMapper.selectCount(Wrappers.<MilestoneStep>lambdaQuery().eq(MilestoneStep::isDone, true));
        int msPct = msTotal == 0 ? 0 : (int) Math.round((msDone * 100.0) / msTotal);

        long todayTotal = taskMapper.selectCount(Wrappers.<FocusTask>lambdaQuery().eq(FocusTask::getFocusDate, today));
        long todayDone = taskMapper.selectCount(Wrappers.<FocusTask>lambdaQuery()
                .eq(FocusTask::getFocusDate, today)
                .eq(FocusTask::getStatus, TaskStatus.DONE));

        List<HealthService.MedicationPlanView> activeMeds = healthService.listMedicationPlans(today).stream()
                .filter(HealthService.MedicationPlanView::active)
                .toList();
        int totalDoses = 0;
        int takenDoses = 0;
        for (var m : activeMeds) {
            totalDoses += m.slots().size();
            takenDoses += (int) m.slots().stream().filter(s -> m.todayTakenSlots().contains(s)).count();
        }
        int pendingDoses = Math.max(0, totalDoses - takenDoses);

        long dueReminders = reminderMapper.selectCount(
                new LambdaQueryWrapper<PersonalReminder>()
                        .eq(PersonalReminder::getStatus, "PENDING")
                        .isNotNull(PersonalReminder::getRemindDate)
                        .le(PersonalReminder::getRemindDate, today.plusDays(7))
        );

        long upcomingFollowUps = medicalCaseMapper.selectCount(
                new LambdaQueryWrapper<MedicalCase>()
                        .ne(MedicalCase::getStage, "RECOVERED")
                        .isNotNull(MedicalCase::getNextFollowUpDate)
                        .ge(MedicalCase::getNextFollowUpDate, today.minusDays(3))
                        .le(MedicalCase::getNextFollowUpDate, today.plusDays(14))
        );

        List<DailyReview> recent3 = reviewMapper.selectList(
                new LambdaQueryWrapper<DailyReview>()
                        .orderByDesc(DailyReview::getReviewDate)
                        .last("LIMIT 3")
        );
        Double recentAvgEnergy = recent3.isEmpty()
                ? null
                : Math.round(recent3.stream().mapToInt(DailyReview::getEnergyLevel).average().orElse(3.0) * 10.0) / 10.0;

        List<String> careTips = buildCareTips(today, activeMeds, pendingDoses, recent3, todayTotal - todayDone);
        List<ButlerAlert> activeAlerts = listActiveAlerts();

        return new DailyBriefing(
                buildGreeting(),
                today,
                goal.getTitle(),
                mainlineDays,
                msPct,
                todayDone,
                todayTotal,
                activeMeds.size(),
                pendingDoses,
                totalDoses,
                dueReminders,
                upcomingFollowUps,
                recentAvgEnergy,
                careTips,
                activeAlerts
        );
    }

    /**
     * 每 30 分钟后台自动巡检一次全库规则，按 alertKey 幂等去重。
     */
    @Scheduled(cron = "0 0/30 * * * *")
    @Transactional
    public List<ButlerAlert> runRulePatrol() {
        LocalDate today = LocalDate.now();

        // 规则 1：今日尚有待服药物
        List<HealthService.MedicationPlanView> activeMeds = healthService.listMedicationPlans(today).stream()
                .filter(HealthService.MedicationPlanView::active)
                .toList();
        int pendingDoses = 0;
        List<String> pendingDrugNames = new ArrayList<>();
        for (var m : activeMeds) {
            long left = m.slots().stream().filter(s -> !m.todayTakenSlots().contains(s)).count();
            if (left > 0) {
                pendingDoses += (int) left;
                pendingDrugNames.add(m.drugName());
            }
        }
        String medKey = "MED_PENDING_" + today;
        if (pendingDoses > 0) {
            upsertAlert(medKey, "WARNING", "HEALTH",
                    "今日还有 " + pendingDoses + " 次药物待服",
                    "涉及药品：" + String.join("、", pendingDrugNames) + "。按医嘱服药并在首页或铃铛一键打卡。",
                    "health");
        } else {
            markDismissedIfExists(medKey);
        }

        // 规则 2：未来 7 天内有长期病程复查
        List<MedicalCase> casesDue = medicalCaseMapper.selectList(
                new LambdaQueryWrapper<MedicalCase>()
                        .ne(MedicalCase::getStage, "RECOVERED")
                        .isNotNull(MedicalCase::getNextFollowUpDate)
                        .ge(MedicalCase::getNextFollowUpDate, today.minusDays(3))
                        .le(MedicalCase::getNextFollowUpDate, today.plusDays(7))
        );
        for (MedicalCase c : casesDue) {
            long days = ChronoUnit.DAYS.between(today, c.getNextFollowUpDate());
            String when = days < 0 ? "已逾期 " + Math.abs(days) + " 天" : (days == 0 ? "就是今天" : days + " 天后");
            upsertAlert("CASE_FOLLOWUP_" + c.getId() + "_" + c.getNextFollowUpDate(),
                    days <= 1 ? "URGENT" : "WARNING", "HEALTH",
                    "病程复查临近：" + c.getTitle() + "（" + when + "）",
                    "主诊：" + safe(c.getPrimaryHospital()) + " " + safe(c.getPrimaryDoctor())
                            + (c.getAttentionNotes() != null && !c.getAttentionNotes().isBlank() ? " · 注意：" + c.getAttentionNotes() : ""),
                    "health");
        }

        // 规则 3：今天到期或已逾期的个人待办提醒
        List<PersonalReminder> overdueOrToday = reminderMapper.selectList(
                new LambdaQueryWrapper<PersonalReminder>()
                        .eq(PersonalReminder::getStatus, "PENDING")
                        .isNotNull(PersonalReminder::getRemindDate)
                        .le(PersonalReminder::getRemindDate, today)
        );
        for (PersonalReminder pr : overdueOrToday) {
            long days = ChronoUnit.DAYS.between(today, pr.getRemindDate());
            String prefix = days < 0 ? "逾期备忘：" : "今日提醒：";
            upsertAlert("PERSONAL_DUE_" + pr.getId() + "_" + pr.getRemindDate(),
                    "HIGH".equals(pr.getPriority()) || days < 0 ? "URGENT" : "WARNING",
                    "GENERAL",
                    prefix + pr.getTitle(),
                    pr.getContent() != null && !pr.getContent().isBlank() ? pr.getContent() : "请及时处理或顺延该条提醒。",
                    "reminders");
        }

        // 规则 4：想法冷静期到期可复议
        List<Thought> dueThoughts = thoughtMapper.selectList(
                new LambdaQueryWrapper<Thought>()
                        .eq(Thought::getStatus, ThoughtStatus.PARKED)
                        .isNotNull(Thought::getCoolingUntil)
                        .le(Thought::getCoolingUntil, today)
        );
        for (Thought t : dueThoughts) {
            String snippet = t.getContent().length() > 26 ? t.getContent().substring(0, 26) + "..." : t.getContent();
            upsertAlert("THOUGHT_COOLING_" + t.getId(), "INFO", "MIND",
                    "冷静期已满，可以复议：「" + snippet + "」",
                    "如果现在依然很想做且不冲击当前唯一主线，可以进入想法漏斗评估立项或坦然放下。",
                    "mind");
        }

        // 规则 5：连续 2 天精力偏低关怀
        List<DailyReview> last2 = reviewMapper.selectList(
                new LambdaQueryWrapper<DailyReview>()
                        .orderByDesc(DailyReview::getReviewDate)
                        .last("LIMIT 2")
        );
        if (last2.size() == 2 && last2.get(0).getEnergyLevel() <= 2 && last2.get(1).getEnergyLevel() <= 2) {
            upsertAlert("LOW_ENERGY_STREAK_" + today, "WARNING", "HEALTH",
                    "连续 2 天精力偏低，建议开启「轻量保底模式」",
                    "近期精力恢复不足，今天把聚焦任务压缩到最轻松的 1 件，今晚优先保障 23:00 前入睡。",
                    "review");
        }

        // 规则 6：超过 4 天未运动温和提醒
        List<WorkoutLog> latestWorkouts = workoutMapper.selectList(
                new LambdaQueryWrapper<WorkoutLog>()
                        .orderByDesc(WorkoutLog::getWorkoutDate)
                        .last("LIMIT 1")
        );
        if (!latestWorkouts.isEmpty()) {
            long gap = ChronoUnit.DAYS.between(latestWorkouts.get(0).getWorkoutDate(), today);
            if (gap >= 4) {
                upsertAlert("NO_WORKOUT_" + today, "INFO", "HEALTH",
                        "已经 " + gap + " 天没记录运动了，抽 15 分钟拉伸或快走吧",
                        "不需要高强度，活动一下肩颈与下肢能明显拉升下午的专注精力。",
                        "health");
            }
        }

        // 规则 7：本月尚未做月度资产盘点（每月 25 号之后提醒）
        if (today.getDayOfMonth() >= 25) {
            String curMonth = YearMonth.now().toString();
            long count = snapshotMapper.selectCount(
                    new LambdaQueryWrapper<AssetSnapshot>().eq(AssetSnapshot::getSnapshotMonth, curMonth)
            );
            if (count == 0) {
                upsertAlert("NO_SNAPSHOT_" + curMonth, "INFO", "FINANCE",
                        curMonth + " 月度资产盘点尚未记录",
                        "花 3 分钟核对现金、投资与本月支出，更新你的财务安全垫与自由跑道。",
                        "finance");
            }
        }

        // 规则 8：未来 5 天内有固定订阅续费
        List<RecurringSubscription> renewingSubs = subscriptionMapper.selectList(
                new LambdaQueryWrapper<RecurringSubscription>()
                        .eq(RecurringSubscription::isActive, true)
                        .isNotNull(RecurringSubscription::getNextBillingDate)
                        .ge(RecurringSubscription::getNextBillingDate, today)
                        .le(RecurringSubscription::getNextBillingDate, today.plusDays(5))
        );
        for (RecurringSubscription s : renewingSubs) {
            long days = ChronoUnit.DAYS.between(today, s.getNextBillingDate());
            upsertAlert("SUB_RENEW_" + s.getId() + "_" + s.getNextBillingDate(), "INFO", "FINANCE",
                    "订阅即将续费：" + s.getName() + "（¥" + s.getAmount() + " · " + (days == 0 ? "今天" : days + "天后") + "）",
                    "如近期很少使用，可在扣费前决定是否暂停订阅，避免隐形支出。",
                    "finance");
        }

        // 规则 9 (V3.2)：重要证件 / 合同 / 保单到期预警
        List<PersonalDocument> docs = documentMapper.selectList(
                new LambdaQueryWrapper<PersonalDocument>().isNotNull(PersonalDocument::getExpiryDate)
        );
        for (PersonalDocument d : docs) {
            long days = ChronoUnit.DAYS.between(today, d.getExpiryDate());
            int lead = d.getRemindDaysBefore() != null && d.getRemindDaysBefore() > 0 ? d.getRemindDaysBefore() : 60;
            if (days <= lead) {
                String level = days <= 7 ? "URGENT" : (days <= 30 ? "WARNING" : "INFO");
                String when = days < 0 ? "已过期 " + Math.abs(days) + " 天" : (days == 0 ? "今天到期" : days + " 天后到期");
                upsertAlert("DOC_EXPIRY_" + d.getId() + "_" + d.getExpiryDate(), level, "FINANCE",
                        "证件/合同临期：" + d.getTitle() + "（" + when + "）",
                        (d.getIssuer() != null ? "签发/机构：" + d.getIssuer() + " · " : "") + "有效期至 " + d.getExpiryDate() + "，请提前预约换领或续签。",
                        "finance");
            }
        }

        // 规则 10 & 11 (V3.2)：重要人脉生日临近（7天内）& 联系周期超期
        List<ImportantPerson> people = personMapper.selectList(null);
        for (ImportantPerson p : people) {
            Long bDays = LifeArchiveService.daysUntilBirthday(p.getBirthday(), today);
            if (bDays != null && bDays <= 7) {
                String when = bDays == 0 ? "就是今天" : bDays + " 天后";
                upsertAlert("PERSON_BDAY_" + p.getId() + "_" + today.getYear(),
                        bDays <= 1 ? "WARNING" : "INFO", "LIFE",
                        "重要生日临近：" + p.getName() + "（" + when + "）",
                        (p.getGiftNotes() != null ? "礼物灵感：" + p.getGiftNotes() : "记得提前准备一句走心祝福或小礼物。"),
                        "life");
            }
            if (p.getLastContactDate() != null && p.getContactIntervalDays() != null && p.getContactIntervalDays() > 0) {
                long since = ChronoUnit.DAYS.between(p.getLastContactDate(), today);
                if (since >= p.getContactIntervalDays()) {
                    upsertAlert("PERSON_CONTACT_" + p.getId() + "_" + p.getLastContactDate(),
                            "INFO", "LIFE",
                            "久未联系：" + p.getName() + "（已 " + since + " 天未问候）",
                            (p.getPreferences() != null ? "TA 的喜好：" + p.getPreferences() + " · " : "") + "抽空发条微信或打个电话聊聊近况吧。",
                            "life");
                }
            }
        }

        // 规则 12 (V3.6)：月度总预算与分类预算 80% / 100% 预警（按月幂等去重）
        String curBudgetMonth = YearMonth.from(today).toString();
        Map<String, Object> budgetData = ledgerBudgetService.getBudgets(curBudgetMonth);
        @SuppressWarnings("unchecked")
        Map<String, Object> totalBudget = (Map<String, Object>) budgetData.get("totalBudget");
        checkBudgetAlert(curBudgetMonth, 0L, "本月总预算", totalBudget);
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> catBudgets = (List<Map<String, Object>>) budgetData.get("categories");
        if (catBudgets != null) {
            for (Map<String, Object> cb : catBudgets) {
                Long cid = ((Number) cb.get("categoryId")).longValue();
                String cname = String.valueOf(cb.get("categoryName"));
                checkBudgetAlert(curBudgetMonth, cid, "「" + cname + "」预算", cb);
            }
        }

        // 规则 13 & 14 (V3.7)：药品补药提醒与有效期临期/过期预警
        List<MedicationPlan> medPlans = medPlanMapper.selectList(
                new LambdaQueryWrapper<MedicationPlan>().eq(MedicationPlan::isActive, true));
        for (MedicationPlan mp : medPlans) {
            if (mp.getEndDate() != null && mp.getEndDate().isBefore(today)) {
                continue;
            }
            if (mp.getExpiryDate() != null) {
                if (mp.getExpiryDate().isBefore(today)) {
                    upsertAlert("MED_EXPIRED_" + mp.getId() + "_" + mp.getExpiryDate(),
                            "URGENT", "HEALTH",
                            "药品已过期，请勿服用：" + mp.getDrugName(),
                            "有效期至 " + mp.getExpiryDate() + "，请及时清理更换。",
                            "health");
                } else if (!mp.getExpiryDate().isAfter(today.plusDays(30))) {
                    long days = ChronoUnit.DAYS.between(today, mp.getExpiryDate());
                    upsertAlert("MED_EXPIRING_" + mp.getId() + "_" + mp.getExpiryDate(),
                            "WARNING", "HEALTH",
                            "药品即将过期：" + mp.getDrugName() + "（" + days + " 天后）",
                            "有效期至 " + mp.getExpiryDate() + "。",
                            "health");
                }
            }
            if (mp.getStockQuantity() != null) {
                BigDecimal qty = mp.getStockQuantity().max(BigDecimal.ZERO);
                BigDecimal dose = (mp.getDosePerIntake() != null && mp.getDosePerIntake().compareTo(BigDecimal.ZERO) > 0)
                        ? mp.getDosePerIntake() : BigDecimal.ONE;
                int dailySlots = Math.max(1, HealthService.parseSlots(mp.getRemindTimes()).size());
                BigDecimal dailyDose = dose.multiply(BigDecimal.valueOf(dailySlots));
                int daysLeft = qty.compareTo(BigDecimal.ZERO) <= 0 ? 0
                        : qty.divide(dailyDose, 0, java.math.RoundingMode.FLOOR).intValue();
                int threshold = mp.getRefillThresholdDays() != null ? mp.getRefillThresholdDays() : 7;
                if (daysLeft <= threshold && mp.getLastRefillAlertDate() == null) {
                    upsertAlert("MED_REFILL_" + mp.getId() + "_" + today,
                            daysLeft == 0 ? "URGENT" : "WARNING", "HEALTH",
                            "药品库存不足：" + mp.getDrugName() + (daysLeft == 0 ? "（已用完）" : "（预计可用 " + daysLeft + " 天）"),
                            "当前余量 " + qty + (mp.getStockUnit() != null ? mp.getStockUnit() : "") + "，请及时补货。",
                            "health");
                    mp.setLastRefillAlertDate(today);
                    medPlanMapper.updateById(mp);
                }
            }
        }

        // 规则 15 (V3.6)：固定订阅扣款待确认记账
        List<RecurringSubscription> dueSubs = subscriptionMapper.selectList(
                new LambdaQueryWrapper<RecurringSubscription>()
                        .eq(RecurringSubscription::isActive, true)
                        .isNotNull(RecurringSubscription::getNextBillingDate)
                        .le(RecurringSubscription::getNextBillingDate, today));
        for (RecurringSubscription s : dueSubs) {
            upsertAlert("SUB_DUE_LEDGER_" + s.getId() + "_" + s.getNextBillingDate(),
                    "INFO", "FINANCE",
                    "订阅扣款待确认：" + s.getName(),
                    "扣款日 " + s.getNextBillingDate() + "，金额 ¥" + s.getAmount() + "，可在订阅清单一键确认记账。",
                    "finance");
        }

        // 规则 16 (V3.7)：体检指标最近一次异常且 30 天内无复查记录提醒
        List<HealthIndicator> allIndicators = indicatorMapper.selectList(
                new LambdaQueryWrapper<HealthIndicator>()
                        .orderByDesc(HealthIndicator::getMeasureDate)
                        .orderByDesc(HealthIndicator::getId));
        if (!allIndicators.isEmpty()) {
            Map<String, IndicatorDefinition> defMap = indicatorService.loadDefMap();
            Map<String, HealthIndicator> latestByCode = new LinkedHashMap<>();
            for (HealthIndicator hi : allIndicators) {
                latestByCode.putIfAbsent(hi.getIndicatorCode(), hi);
            }
            for (HealthIndicator latest : latestByCode.values()) {
                IndicatorDefinition def = defMap.get(latest.getIndicatorCode());
                String abn = indicatorService.computeAbnormal(latest, def);
                if (("HIGH".equals(abn) || "LOW".equals(abn))
                        && !latest.getMeasureDate().isAfter(today.minusDays(30))) {
                    String name = def != null ? def.getName() : latest.getIndicatorCode();
                    String tag = "HIGH".equals(abn) ? "偏高" : "偏低";
                    upsertAlert("IND_RECHECK_" + latest.getIndicatorCode() + "_" + latest.getMeasureDate(),
                            "WARNING", "HEALTH",
                            "指标异常待复查：" + name + "（" + tag + "）",
                            "上次测量于 " + latest.getMeasureDate() + "（" + latest.getMeasureValue()
                                    + (latest.getUnit() != null ? " " + latest.getUnit() : "") + "），已超过 30 天未复查。",
                            "health");
                }
            }
        }

        return listActiveAlerts();
    }

    private void checkBudgetAlert(String month, long categoryId, String label, Map<String, Object> progress) {
        if (progress == null || progress.get("amount") == null) return;
        String status = String.valueOf(progress.get("status"));
        Object spent = progress.get("spent");
        Object amount = progress.get("amount");
        Object percent = progress.get("percent");
        if ("EXCEEDED".equals(status)) {
            upsertAlert("BUDGET_100_" + month + "_" + categoryId,
                    "URGENT", "FINANCE",
                    label + "已超支（" + percent + "%）",
                    month + " 已支出 ¥" + spent + "，超出预算 ¥" + amount + "。",
                    "finance");
        } else if ("WARNING".equals(status)) {
            upsertAlert("BUDGET_80_" + month + "_" + categoryId,
                    "WARNING", "FINANCE",
                    label + "已使用 " + percent + "%",
                    month + " 已支出 ¥" + spent + " / 预算 ¥" + amount + "，注意控制后续开销。",
                    "finance");
        }
    }

    @Transactional(readOnly = true)
    public List<ButlerAlert> listActiveAlerts() {
        List<ButlerAlert> list = alertMapper.selectList(
                new LambdaQueryWrapper<ButlerAlert>()
                        .eq(ButlerAlert::isDismissed, false)
                        .orderByDesc(ButlerAlert::getCreatedAt)
                        .orderByDesc(ButlerAlert::getId)
        );
        list.sort(Comparator
                .comparingInt((ButlerAlert a) -> levelRank(a.getLevel()))
                .thenComparing(ButlerAlert::getCreatedAt, Comparator.reverseOrder()));
        return list;
    }

    @Transactional
    public void dismissAlert(Long id) {
        ButlerAlert a = alertMapper.selectById(id);
        if (a == null) {
            throw new ResourceNotFoundException("未找到管家提醒: " + id);
        }
        a.setDismissed(true);
        alertMapper.updateById(a);
    }

    @Transactional(readOnly = true)
    public EveningDraft buildEveningDraft() {
        LocalDate today = LocalDate.now();
        List<FocusTask> todayTasks = taskMapper.selectList(
                Wrappers.<FocusTask>lambdaQuery().eq(FocusTask::getFocusDate, today)
        );
        List<FocusTask> doneTasks = todayTasks.stream().filter(t -> t.getStatus() == TaskStatus.DONE).toList();

        List<HealthService.MedicationPlanView> activeMeds = healthService.listMedicationPlans(today).stream()
                .filter(HealthService.MedicationPlanView::active)
                .toList();
        int totalDoses = 0;
        int takenDoses = 0;
        for (var m : activeMeds) {
            totalDoses += m.slots().size();
            takenDoses += (int) m.slots().stream().filter(s -> m.todayTakenSlots().contains(s)).count();
        }

        long totalHabits = habitMapper.selectCount(null);
        long habitsDone = checkinMapper.selectCount(
                Wrappers.<HabitCheckin>lambdaQuery().eq(HabitCheckin::getCheckinDate, today)
        );

        List<WorkoutLog> todayWorkouts = workoutMapper.selectList(
                Wrappers.<WorkoutLog>lambdaQuery().eq(WorkoutLog::getWorkoutDate, today)
        );
        int workoutMins = todayWorkouts.stream().mapToInt(WorkoutLog::getDurationMinutes).sum();
        long parkedCount = thoughtMapper.selectCount(
                Wrappers.<Thought>lambdaQuery().eq(Thought::getStatus, ThoughtStatus.PARKED)
        );

        StringBuilder progress = new StringBuilder();
        if (!doneTasks.isEmpty()) {
            progress.append("主线推进：完成了 ")
                    .append(doneTasks.stream().map(FocusTask::getTitle).reduce((a, b) -> a + "、" + b).orElse(""))
                    .append("（").append(doneTasks.size()).append("/").append(todayTasks.size()).append("）。");
        } else {
            progress.append("今天主线任务暂未勾选完成，明天挑最小的一步重新启动。");
        }
        if (totalDoses > 0) {
            progress.append("\n用药照顾：今日按计划服药 ").append(takenDoses).append("/").append(totalDoses).append(" 次。");
        }
        if (totalHabits > 0) {
            progress.append("\n生活基本盘：完成习惯打卡 ").append(habitsDone).append("/").append(totalHabits).append(" 项");
            if (workoutMins > 0) {
                progress.append("，并运动了 ").append(workoutMins).append(" 分钟");
            }
            progress.append("。");
        }

        String distraction = parkedCount > 0
                ? "今日想法停车场暂存 " + parkedCount + " 条念头，未打断主线节奏，可留待冷静期后统一评估。"
                : "今日整体专注度平稳，无明显分心岔路。";

        int suggestedEnergy = 3;
        if (doneTasks.size() >= 2 && habitsDone >= Math.max(1, totalHabits / 2)) {
            suggestedEnergy = 4;
        }
        if (!todayWorkouts.isEmpty() && doneTasks.size() >= todayTasks.size() && !todayTasks.isEmpty()) {
            suggestedEnergy = 5;
        }

        return new EveningDraft(
                today,
                suggestedEnergy,
                progress.toString(),
                distraction,
                doneTasks.size(),
                todayTasks.size(),
                takenDoses,
                totalDoses,
                (int) habitsDone,
                (int) totalHabits,
                workoutMins,
                parkedCount
        );
    }

    private List<String> buildCareTips(
            LocalDate today,
            List<HealthService.MedicationPlanView> activeMeds,
            int pendingDoses,
            List<DailyReview> recent3,
            long todoTasks
    ) {
        List<String> tips = new ArrayList<>();
        if (!activeMeds.isEmpty() && pendingDoses > 0) {
            tips.add("你当前有 " + activeMeds.size() + " 种在服药物/补剂，今日还剩 " + pendingDoses + " 次待服，记得按饭前/饭后要求按时服药。");
        } else if (!activeMeds.isEmpty()) {
            tips.add("今日在服药物已全部打卡完成，继续保持良好作息帮助身体恢复。");
        }
        if (!recent3.isEmpty()) {
            double avg = recent3.stream().mapToInt(DailyReview::getEnergyLevel).average().orElse(3.0);
            if (avg <= 2.5) {
                tips.add("近 3 天平均精力偏低（" + String.format("%.1f", avg) + "/5），今天把目标放轻，稳住 1 件核心小动作就是胜利。");
            } else if (avg >= 4.0) {
                tips.add("近 3 天状态很稳（均精力 " + String.format("%.1f", avg) + "/5），适合优先攻克主线里最关键的一块硬骨头。");
            }
        }
        if (todoTasks > 3) {
            tips.add("今日未完成聚焦任务达到 " + todoTasks + " 件，建议删减或先专攻第 1 件，其余杂念放进停车场。");
        }
        if (tips.isEmpty()) {
            tips.add("节奏平稳有序，专注推进当前唯一主线，顺手照顾好水分与睡眠。");
        }
        return tips;
    }

    private void upsertAlert(String key, String level, String category, String title, String detail, String actionDomain) {
        ButlerAlert existing = alertMapper.selectOne(
                new LambdaQueryWrapper<ButlerAlert>().eq(ButlerAlert::getAlertKey, key)
        );
        if (existing != null) {
            if (!existing.isDismissed()) {
                existing.setLevel(level);
                existing.setTitle(title);
                existing.setDetail(detail);
                alertMapper.updateById(existing);
            }
            return;
        }
        ButlerAlert alert = new ButlerAlert();
        alert.setAlertKey(key);
        alert.setLevel(level);
        alert.setCategory(category);
        alert.setTitle(title);
        alert.setDetail(detail);
        alert.setActionDomain(actionDomain);
        alert.setDismissed(false);
        alert.setCreatedAt(Instant.now());
        alertMapper.insert(alert);
    }

    private void markDismissedIfExists(String key) {
        ButlerAlert existing = alertMapper.selectOne(
                new LambdaQueryWrapper<ButlerAlert>().eq(ButlerAlert::getAlertKey, key)
        );
        if (existing != null && !existing.isDismissed()) {
            existing.setDismissed(true);
            alertMapper.updateById(existing);
        }
    }

    private int levelRank(String level) {
        return switch (level != null ? level : "INFO") {
            case "URGENT" -> 0;
            case "WARNING" -> 1;
            default -> 2;
        };
    }

    private String buildGreeting() {
        int hour = LocalTime.now().getHour();
        if (hour < 6) return "夜深了，早点休息";
        if (hour < 12) return "早上好，今日管家简报已备好";
        if (hour < 18) return "下午好，稳住节奏推进主线";
        return "晚上好，准备温和收口今天吧";
    }

    private String safe(String s) {
        return s != null ? s : "";
    }
}
