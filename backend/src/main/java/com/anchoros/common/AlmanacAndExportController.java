package com.anchoros.common;

import com.anchoros.butler.ButlerRuleConfigMapper;
import com.anchoros.finance.AssetSnapshot;
import com.anchoros.finance.AssetSnapshotMapper;
import com.anchoros.finance.RecurringSubscription;
import com.anchoros.finance.RecurringSubscriptionMapper;
import com.anchoros.health.*;
import com.anchoros.inbox.*;
import com.anchoros.ledger.*;
import com.anchoros.life.*;
import com.anchoros.mainline.*;
import com.anchoros.pipeline.JobApplicationMapper;
import com.anchoros.reminder.PersonalReminder;
import com.anchoros.reminder.PersonalReminderMapper;
import com.anchoros.review.DailyReview;
import com.anchoros.review.DailyReviewMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * 跨领域聚合控制器：
 * 1) 跨领域年度人生年鉴 GET /api/reviews/almanac
 * 2) 全局跨模块近期提醒 GET /api/summary/reminders（聚合个人备忘提醒 + 今日待服药 + 医疗复查 + 冷静期 + 旅行 + 订阅）
 * 3) 全量个人数据一键 JSON 备份 GET /api/export/backup
 */
@RestController
public class AlmanacAndExportController {

    private final MainlineGoalMapper goalMapper;
    private final FocusTaskMapper taskMapper;
    private final MilestoneMapper milestoneMapper;
    private final MilestoneStepMapper stepMapper;
    private final ThoughtMapper thoughtMapper;
    private final KnowledgeNoteMapper noteMapper;
    private final LearningTopicMapper learningMapper;
    private final JobApplicationMapper jobMapper;
    private final HealthProfileMapper healthProfileMapper;
    private final MedicalCaseMapper medicalCaseMapper;
    private final MedicalRecordMapper medicalMapper;
    private final MedicationPlanMapper medPlanMapper;
    private final MedicationLogMapper medLogMapper;
    private final MedicationStockLogMapper medStockLogMapper;
    private final IndicatorDefinitionMapper indicatorDefMapper;
    private final HealthIndicatorMapper indicatorMapper;
    private final WorkoutLogMapper workoutMapper;
    private final HabitMapper habitMapper;
    private final HabitCheckinMapper checkinMapper;
    private final MediaItemMapper mediaMapper;
    private final TravelTripMapper tripMapper;
    private final AssetSnapshotMapper snapshotMapper;
    private final RecurringSubscriptionMapper subscriptionMapper;
    private final PersonalReminderMapper personalReminderMapper;
    private final PersonalDocumentMapper documentMapper;
    private final ImportantPersonMapper personMapper;
    private final DailyReviewMapper reviewMapper;
    private final LedgerEntryMapper ledgerEntryMapper;
    private final LedgerAccountMapper ledgerAccountMapper;
    private final LedgerCategoryMapper ledgerCategoryMapper;
    private final LedgerBudgetMapper ledgerBudgetMapper;
    private final LedgerImportRuleMapper ledgerImportRuleMapper;
    private final FocusSessionMapper focusSessionMapper;
    private final ButlerRuleConfigMapper butlerRuleConfigMapper;
    private final DailyHealthLogMapper dailyHealthLogMapper;
    private final HealthStandardMapper healthStandardMapper;
    private final PersonalGoalMapper personalGoalMapper;
    private final PersonalGoalTaskMapper personalGoalTaskMapper;
    private final PersonalItemMapper personalItemMapper;
    private final LoanRecordMapper loanRecordMapper;
    private final DiaryEntryMapper diaryEntryMapper;

    public AlmanacAndExportController(
            MainlineGoalMapper goalMapper,
            FocusTaskMapper taskMapper,
            MilestoneMapper milestoneMapper,
            MilestoneStepMapper stepMapper,
            ThoughtMapper thoughtMapper,
            KnowledgeNoteMapper noteMapper,
            LearningTopicMapper learningMapper,
            JobApplicationMapper jobMapper,
            HealthProfileMapper healthProfileMapper,
            MedicalCaseMapper medicalCaseMapper,
            MedicalRecordMapper medicalMapper,
            MedicationPlanMapper medPlanMapper,
            MedicationLogMapper medLogMapper,
            MedicationStockLogMapper medStockLogMapper,
            IndicatorDefinitionMapper indicatorDefMapper,
            HealthIndicatorMapper indicatorMapper,
            WorkoutLogMapper workoutMapper,
            HabitMapper habitMapper,
            HabitCheckinMapper checkinMapper,
            MediaItemMapper mediaMapper,
            TravelTripMapper tripMapper,
            AssetSnapshotMapper snapshotMapper,
            RecurringSubscriptionMapper subscriptionMapper,
            PersonalReminderMapper personalReminderMapper,
            PersonalDocumentMapper documentMapper,
            ImportantPersonMapper personMapper,
            DailyReviewMapper reviewMapper,
            LedgerEntryMapper ledgerEntryMapper,
            LedgerAccountMapper ledgerAccountMapper,
            LedgerCategoryMapper ledgerCategoryMapper,
            LedgerBudgetMapper ledgerBudgetMapper,
            LedgerImportRuleMapper ledgerImportRuleMapper,
            FocusSessionMapper focusSessionMapper,
            ButlerRuleConfigMapper butlerRuleConfigMapper,
            DailyHealthLogMapper dailyHealthLogMapper,
            HealthStandardMapper healthStandardMapper,
            PersonalGoalMapper personalGoalMapper,
            PersonalGoalTaskMapper personalGoalTaskMapper,
            PersonalItemMapper personalItemMapper,
            LoanRecordMapper loanRecordMapper,
            DiaryEntryMapper diaryEntryMapper
    ) {
        this.goalMapper = goalMapper;
        this.taskMapper = taskMapper;
        this.milestoneMapper = milestoneMapper;
        this.stepMapper = stepMapper;
        this.thoughtMapper = thoughtMapper;
        this.noteMapper = noteMapper;
        this.learningMapper = learningMapper;
        this.jobMapper = jobMapper;
        this.healthProfileMapper = healthProfileMapper;
        this.medicalCaseMapper = medicalCaseMapper;
        this.medicalMapper = medicalMapper;
        this.medPlanMapper = medPlanMapper;
        this.medLogMapper = medLogMapper;
        this.medStockLogMapper = medStockLogMapper;
        this.indicatorDefMapper = indicatorDefMapper;
        this.indicatorMapper = indicatorMapper;
        this.workoutMapper = workoutMapper;
        this.habitMapper = habitMapper;
        this.checkinMapper = checkinMapper;
        this.mediaMapper = mediaMapper;
        this.tripMapper = tripMapper;
        this.snapshotMapper = snapshotMapper;
        this.subscriptionMapper = subscriptionMapper;
        this.personalReminderMapper = personalReminderMapper;
        this.documentMapper = documentMapper;
        this.personMapper = personMapper;
        this.reviewMapper = reviewMapper;
        this.ledgerEntryMapper = ledgerEntryMapper;
        this.ledgerAccountMapper = ledgerAccountMapper;
        this.ledgerCategoryMapper = ledgerCategoryMapper;
        this.ledgerBudgetMapper = ledgerBudgetMapper;
        this.ledgerImportRuleMapper = ledgerImportRuleMapper;
        this.focusSessionMapper = focusSessionMapper;
        this.butlerRuleConfigMapper = butlerRuleConfigMapper;
        this.dailyHealthLogMapper = dailyHealthLogMapper;
        this.healthStandardMapper = healthStandardMapper;
        this.personalGoalMapper = personalGoalMapper;
        this.personalGoalTaskMapper = personalGoalTaskMapper;
        this.personalItemMapper = personalItemMapper;
        this.loanRecordMapper = loanRecordMapper;
        this.diaryEntryMapper = diaryEntryMapper;
    }

    public record ReminderItem(
            String type,
            String domain,
            String title,
            LocalDate date,
            long daysLeft,
            String tag
    ) {}

    public record LifeAlmanac(
            int year,
            long completedTasks,
            long reviewDays,
            Double avgEnergy,
            long workoutsCount,
            int workoutMinutes,
            long medicalVisitsCount,
            long finishedBooks,
            long finishedMovies,
            long finishedOtherMedia,
            long completedTrips,
            long plannedTrips,
            long learningTopicsCount,
            long knowledgeNotesCount,
            long incubatedIdeasCount,
            Double latestNetWorth,
            Double runwayMonths,
            List<String> highlights,
            BigDecimal ledgerIncome,
            BigDecimal ledgerExpense,
            BigDecimal ledgerBalance
    ) {}

    @GetMapping("/api/reviews/almanac")
    public ApiResponse<LifeAlmanac> getAlmanac(@RequestParam(required = false) Integer year) {
        int targetYear = year != null ? year : LocalDate.now().getYear();
        LocalDate start = LocalDate.of(targetYear, 1, 1);
        LocalDate end = LocalDate.of(targetYear, 12, 31);

        long completedTasks = taskMapper.selectCount(
                new LambdaQueryWrapper<FocusTask>()
                        .eq(FocusTask::getStatus, TaskStatus.DONE)
                        .ge(FocusTask::getFocusDate, start)
                        .le(FocusTask::getFocusDate, end)
        );

        List<DailyReview> reviews = reviewMapper.selectList(
                new LambdaQueryWrapper<DailyReview>()
                        .ge(DailyReview::getReviewDate, start)
                        .le(DailyReview::getReviewDate, end)
                        .orderByDesc(DailyReview::getReviewDate)
        );
        Double avgEnergy = reviews.isEmpty()
                ? null
                : Math.round(reviews.stream().mapToInt(DailyReview::getEnergyLevel).average().orElse(0.0) * 10.0) / 10.0;

        List<WorkoutLog> workouts = workoutMapper.selectList(
                new LambdaQueryWrapper<WorkoutLog>()
                        .ge(WorkoutLog::getWorkoutDate, start)
                        .le(WorkoutLog::getWorkoutDate, end)
        );
        int workoutMinutes = workouts.stream().mapToInt(WorkoutLog::getDurationMinutes).sum();

        long medicalVisits = medicalMapper.selectCount(
                new LambdaQueryWrapper<MedicalRecord>()
                        .ge(MedicalRecord::getVisitDate, start)
                        .le(MedicalRecord::getVisitDate, end)
        );

        List<MediaItem> doneMedia = mediaMapper.selectList(
                new LambdaQueryWrapper<MediaItem>().eq(MediaItem::getStatus, "DONE")
        );
        long finishedBooks = doneMedia.stream().filter(m -> "BOOK".equals(m.getMediaType())).count();
        long finishedMovies = doneMedia.stream().filter(m -> "MOVIE".equals(m.getMediaType())).count();
        long finishedOther = doneMedia.size() - finishedBooks - finishedMovies;

        List<TravelTrip> allTrips = tripMapper.selectList(null);
        long completedTrips = allTrips.stream().filter(t -> "DONE".equals(t.getStatus())).count();
        long plannedTrips = allTrips.stream().filter(t -> "PLANNED".equals(t.getStatus())).count();

        long learningTopics = learningMapper.selectCount(null);
        long knowledgeNotes = noteMapper.selectCount(null);
        long incubatedIdeas = thoughtMapper.selectCount(
                new LambdaQueryWrapper<Thought>()
                        .in(Thought::getDecisionOutcome, List.of("DO_NOW", "INCUBATING"))
        );

        List<AssetSnapshot> snapshots = snapshotMapper.selectList(
                new LambdaQueryWrapper<AssetSnapshot>().orderByDesc(AssetSnapshot::getSnapshotMonth)
        );
        Double latestNetWorth = null;
        Double runwayMonths = null;
        if (!snapshots.isEmpty()) {
            AssetSnapshot latest = snapshots.get(0);
            latestNetWorth = latest.getNetWorth();
            if (latest.getMonthlyExpense() > 0) {
                runwayMonths = Math.round((Math.max(0, latest.getCashAmount() + latest.getInvestmentAmount() - latest.getDebtAmount()) / latest.getMonthlyExpense()) * 10.0) / 10.0;
            }
        }

        List<String> highlights = new ArrayList<>();
        allTrips.stream()
                .filter(t -> "DONE".equals(t.getStatus()))
                .limit(2)
                .forEach(t -> highlights.add("旅行足迹：" + t.getDestination()));
        doneMedia.stream()
                .filter(m -> m.getRating() != null && m.getRating() >= 5)
                .limit(2)
                .forEach(m -> highlights.add("五星推荐：《" + m.getTitle() + "》"));
        reviews.stream()
                .filter(r -> r.getEnergyLevel() >= 4 && r.getProgressNote() != null && !r.getProgressNote().isBlank())
                .limit(2)
                .forEach(r -> highlights.add(r.getReviewDate() + " 高光：" + r.getProgressNote()));

        List<LedgerEntry> yearLedger = ledgerEntryMapper.selectList(
                new LambdaQueryWrapper<LedgerEntry>()
                        .ne(LedgerEntry::getEntryType, "TRANSFER")
                        .ge(LedgerEntry::getEntryDate, start)
                        .le(LedgerEntry::getEntryDate, end)
        );
        BigDecimal ledgerIncome = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        BigDecimal ledgerExpense = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        for (LedgerEntry e : yearLedger) {
            if (e.getAmount() == null) continue;
            if ("INCOME".equals(e.getEntryType())) {
                ledgerIncome = ledgerIncome.add(e.getAmount());
            } else if ("EXPENSE".equals(e.getEntryType())) {
                ledgerExpense = ledgerExpense.add(e.getAmount());
            }
        }
        BigDecimal ledgerBalance = ledgerIncome.subtract(ledgerExpense);

        return ApiResponse.ok(new LifeAlmanac(
                targetYear,
                completedTasks,
                reviews.size(),
                avgEnergy,
                workouts.size(),
                workoutMinutes,
                medicalVisits,
                finishedBooks,
                finishedMovies,
                finishedOther,
                completedTrips,
                plannedTrips,
                learningTopics,
                knowledgeNotes,
                incubatedIdeas,
                latestNetWorth,
                runwayMonths,
                highlights,
                ledgerIncome,
                ledgerExpense,
                ledgerBalance
        ));
    }

    @GetMapping("/api/summary/reminders")
    public ApiResponse<List<ReminderItem>> getReminders() {
        LocalDate today = LocalDate.now();
        LocalDate horizon = today.plusDays(60);
        List<ReminderItem> list = new ArrayList<>();

        // 0. 个人自定义待办提醒（未来 30 天内或已过期）
        List<PersonalReminder> personal = personalReminderMapper.selectList(
                new LambdaQueryWrapper<PersonalReminder>()
                        .eq(PersonalReminder::getStatus, "PENDING")
                        .isNotNull(PersonalReminder::getRemindDate)
                        .le(PersonalReminder::getRemindDate, today.plusDays(30))
        );
        for (PersonalReminder pr : personal) {
            long days = ChronoUnit.DAYS.between(today, pr.getRemindDate());
            String timeSuffix = pr.getRemindTime() != null ? " " + pr.getRemindTime() : "";
            list.add(new ReminderItem("PERSONAL", "reminders", pr.getTitle() + timeSuffix, pr.getRemindDate(), days, "个人提醒"));
        }

        // 1. 医疗复查提醒
        List<MedicalRecord> medicals = medicalMapper.selectList(
                new LambdaQueryWrapper<MedicalRecord>()
                        .isNotNull(MedicalRecord::getFollowUpDate)
                        .ge(MedicalRecord::getFollowUpDate, today.minusDays(7))
                        .le(MedicalRecord::getFollowUpDate, horizon)
        );
        for (MedicalRecord m : medicals) {
            long days = ChronoUnit.DAYS.between(today, m.getFollowUpDate());
            String subject = m.getDiseaseName() != null && !m.getDiseaseName().isBlank()
                    ? m.getDiseaseName() + " · " + m.getHospital()
                    : m.getHospital() + (m.getDepartment() != null && !m.getDepartment().isBlank() ? " · " + m.getDepartment() : "");
            list.add(new ReminderItem("MEDICAL", "health", "复查提醒：" + subject, m.getFollowUpDate(), days, "健康复查"));
        }

        // 2. 想法冷静期到期决策
        List<Thought> coolingThoughts = thoughtMapper.selectList(
                new LambdaQueryWrapper<Thought>()
                        .eq(Thought::getStatus, ThoughtStatus.PARKED)
                        .isNotNull(Thought::getCoolingUntil)
                        .le(Thought::getCoolingUntil, today.plusDays(14))
        );
        for (Thought t : coolingThoughts) {
            long days = ChronoUnit.DAYS.between(today, t.getCoolingUntil());
            String snippet = t.getContent().length() > 24 ? t.getContent().substring(0, 24) + "..." : t.getContent();
            list.add(new ReminderItem("COOLING", "work", "冷静期复议：" + snippet, t.getCoolingUntil(), days, "想法决策"));
        }

        // 3. 即将出发的旅行计划
        List<TravelTrip> trips = tripMapper.selectList(
                new LambdaQueryWrapper<TravelTrip>()
                        .eq(TravelTrip::getStatus, "PLANNED")
                        .isNotNull(TravelTrip::getStartDate)
                        .ge(TravelTrip::getStartDate, today)
                        .le(TravelTrip::getStartDate, horizon)
        );
        for (TravelTrip t : trips) {
            long days = ChronoUnit.DAYS.between(today, t.getStartDate());
            list.add(new ReminderItem("TRAVEL", "life", "即将出发：" + t.getDestination(), t.getStartDate(), days, "旅行计划"));
        }

        // 4. 固定订阅续费提醒
        List<RecurringSubscription> subs = subscriptionMapper.selectList(
                new LambdaQueryWrapper<RecurringSubscription>()
                        .eq(RecurringSubscription::isActive, true)
                        .isNotNull(RecurringSubscription::getNextBillingDate)
                        .ge(RecurringSubscription::getNextBillingDate, today.minusDays(3))
                        .le(RecurringSubscription::getNextBillingDate, today.plusDays(30))
        );
        for (RecurringSubscription s : subs) {
            long days = ChronoUnit.DAYS.between(today, s.getNextBillingDate());
            list.add(new ReminderItem("SUBSCRIPTION", "finance", "订阅续费：" + s.getName() + " (¥" + s.getAmount() + ")", s.getNextBillingDate(), days, "财务订阅"));
        }

        // 5. 重要证件 / 合同 / 保单到期提醒
        List<PersonalDocument> docs = documentMapper.selectList(
                new LambdaQueryWrapper<PersonalDocument>().isNotNull(PersonalDocument::getExpiryDate)
        );
        for (PersonalDocument d : docs) {
            long days = ChronoUnit.DAYS.between(today, d.getExpiryDate());
            int lead = d.getRemindDaysBefore() != null && d.getRemindDaysBefore() > 0 ? d.getRemindDaysBefore() : 60;
            if (days <= lead) {
                list.add(new ReminderItem("DOCUMENT", "finance", "证件/合同到期：" + d.getTitle(), d.getExpiryDate(), days, "证件保单"));
            }
        }

        // 6. 重要人脉 30 天内生日提醒
        List<ImportantPerson> people = personMapper.selectList(null);
        for (ImportantPerson p : people) {
            LocalDate nextBday = LifeArchiveService.nextBirthdayDate(p.getBirthday(), today);
            if (nextBday != null) {
                long days = ChronoUnit.DAYS.between(today, nextBday);
                if (days <= 30) {
                    list.add(new ReminderItem("BIRTHDAY", "life", p.getName() + " 的生日", nextBday, days, "重要人脉"));
                }
            }
        }

        list.sort(Comparator.comparingLong(ReminderItem::daysLeft));
        return ApiResponse.ok(list);
    }

    @GetMapping("/api/export/backup")
    public ResponseEntity<Map<String, Object>> exportBackup() {
        Map<String, Object> backup = new LinkedHashMap<>();
        backup.put("app", "AnchorOS Personal Life OS");
        backup.put("version", "V3.3");
        backup.put("exportedAt", Instant.now().toString());
        backup.put("mainlineGoals", goalMapper.selectList(null));
        backup.put("focusTasks", taskMapper.selectList(null));
        backup.put("milestones", milestoneMapper.selectList(null));
        backup.put("milestoneSteps", stepMapper.selectList(null));
        backup.put("thoughts", thoughtMapper.selectList(null));
        backup.put("knowledgeNotes", noteMapper.selectList(null));
        backup.put("learningTopics", learningMapper.selectList(null));
        backup.put("jobApplications", jobMapper.selectList(null));
        backup.put("healthProfiles", healthProfileMapper.selectList(null));
        backup.put("medicalCases", medicalCaseMapper.selectList(null));
        backup.put("medicalRecords", medicalMapper.selectList(null));
        backup.put("medicationPlans", medPlanMapper.selectList(null));
        backup.put("medicationLogs", medLogMapper.selectList(null));
        backup.put("workoutLogs", workoutMapper.selectList(null));
        backup.put("habits", habitMapper.selectList(null));
        backup.put("habitCheckins", checkinMapper.selectList(null));
        backup.put("mediaItems", mediaMapper.selectList(null));
        backup.put("travelTrips", tripMapper.selectList(null));
        backup.put("assetSnapshots", snapshotMapper.selectList(null));
        backup.put("recurringSubscriptions", subscriptionMapper.selectList(null));
        backup.put("personalDocuments", documentMapper.selectList(null));
        backup.put("importantPeople", personMapper.selectList(null));
        backup.put("personalReminders", personalReminderMapper.selectList(null));
        backup.put("dailyReviews", reviewMapper.selectList(null));
        backup.put("ledgerAccounts", ledgerAccountMapper.selectList(null));
        backup.put("ledgerCategories", ledgerCategoryMapper.selectList(null));
        backup.put("ledgerEntries", ledgerEntryMapper.selectList(null));
        backup.put("ledgerBudgets", ledgerBudgetMapper.selectList(null));
        backup.put("ledgerImportRules", ledgerImportRuleMapper.selectList(null));
        backup.put("medicationStockLogs", medStockLogMapper.selectList(null));
        backup.put("indicatorDefinitions", indicatorDefMapper.selectList(null));
        backup.put("healthIndicators", indicatorMapper.selectList(null));
        backup.put("focusSessions", focusSessionMapper.selectList(null));
        backup.put("butlerRuleConfigs", butlerRuleConfigMapper.selectList(null));
        backup.put("dailyHealthLogs", dailyHealthLogMapper.selectList(null));
        backup.put("healthStandards", healthStandardMapper.selectList(null));
        backup.put("personalGoals", personalGoalMapper.selectList(null));
        backup.put("personalGoalTasks", personalGoalTaskMapper.selectList(null));
        backup.put("personalItems", personalItemMapper.selectList(null));
        backup.put("loanRecords", loanRecordMapper.selectList(null));
        backup.put("diaryEntries", diaryEntryMapper.selectList(null));

        String filename = "anchor-os-backup-" + LocalDate.now() + ".json";
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.APPLICATION_JSON)
                .body(backup);
    }
}
