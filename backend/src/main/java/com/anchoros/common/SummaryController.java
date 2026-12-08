package com.anchoros.common;

import com.anchoros.inbox.KnowledgeNoteMapper;
import com.anchoros.inbox.Thought;
import com.anchoros.inbox.ThoughtMapper;
import com.anchoros.inbox.ThoughtStatus;
import com.anchoros.life.HabitCheckin;
import com.anchoros.life.HabitCheckinMapper;
import com.anchoros.life.HabitMapper;
import com.anchoros.mainline.FocusTask;
import com.anchoros.mainline.FocusTaskMapper;
import com.anchoros.mainline.MainlineGoal;
import com.anchoros.mainline.MainlineService;
import com.anchoros.mainline.MilestoneStep;
import com.anchoros.mainline.MilestoneStepMapper;
import com.anchoros.mainline.TaskStatus;
import com.anchoros.pipeline.JobApplication;
import com.anchoros.pipeline.JobApplicationMapper;
import com.anchoros.pipeline.JobStage;
import com.anchoros.review.DailyReviewMapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@RestController
@RequestMapping("/api/summary")
public class SummaryController {

    private final MainlineService mainlineService;
    private final FocusTaskMapper taskMapper;
    private final MilestoneStepMapper stepMapper;
    private final ThoughtMapper thoughtMapper;
    private final KnowledgeNoteMapper noteMapper;
    private final HabitMapper habitMapper;
    private final HabitCheckinMapper habitCheckinMapper;
    private final JobApplicationMapper jobMapper;
    private final DailyReviewMapper reviewMapper;

    public SummaryController(
            MainlineService mainlineService,
            FocusTaskMapper taskMapper,
            MilestoneStepMapper stepMapper,
            ThoughtMapper thoughtMapper,
            KnowledgeNoteMapper noteMapper,
            HabitMapper habitMapper,
            HabitCheckinMapper habitCheckinMapper,
            JobApplicationMapper jobMapper,
            DailyReviewMapper reviewMapper
    ) {
        this.mainlineService = mainlineService;
        this.taskMapper = taskMapper;
        this.stepMapper = stepMapper;
        this.thoughtMapper = thoughtMapper;
        this.noteMapper = noteMapper;
        this.habitMapper = habitMapper;
        this.habitCheckinMapper = habitCheckinMapper;
        this.jobMapper = jobMapper;
        this.reviewMapper = reviewMapper;
    }

    public record WorkspaceSummary(
            long mainlineDays,
            long todayTotalTasks,
            long todayDoneTasks,
            long parkedThoughts,
            long totalReviews,
            long milestoneDoneSteps,
            long milestoneTotalSteps,
            int milestonePercent,
            long totalNotes,
            long todayHabitsDone,
            long totalHabits,
            long totalJobs,
            long interviewingJobs,
            long offerJobs
    ) {}

    @GetMapping
    public ApiResponse<WorkspaceSummary> getSummary() {
        LocalDate today = LocalDate.now();
        MainlineGoal goal = mainlineService.getOrCreateActiveGoal();
        long days = Math.max(1, ChronoUnit.DAYS.between(goal.getStartDate(), today) + 1);

        long totalTasks = taskMapper.selectCount(
                Wrappers.<FocusTask>lambdaQuery().eq(FocusTask::getFocusDate, today)
        );
        long doneTasks = taskMapper.selectCount(
                Wrappers.<FocusTask>lambdaQuery()
                        .eq(FocusTask::getFocusDate, today)
                        .eq(FocusTask::getStatus, TaskStatus.DONE)
        );
        long parked = thoughtMapper.selectCount(
                Wrappers.<Thought>lambdaQuery().eq(Thought::getStatus, ThoughtStatus.PARKED)
        );
        long reviews = reviewMapper.selectCount(null);

        long msTotal = stepMapper.selectCount(null);
        long msDone = stepMapper.selectCount(
                Wrappers.<MilestoneStep>lambdaQuery().eq(MilestoneStep::isDone, true)
        );
        int msPct = msTotal == 0 ? 0 : (int) Math.round((msDone * 100.0) / msTotal);

        long notes = noteMapper.selectCount(null);
        long totalHabits = habitMapper.selectCount(null);
        long todayHabitsDone = habitCheckinMapper.selectCount(
                Wrappers.<HabitCheckin>lambdaQuery().eq(HabitCheckin::getCheckinDate, today)
        );
        long totalJobs = jobMapper.selectCount(null);
        long interviewingJobs = jobMapper.selectCount(
                Wrappers.<JobApplication>lambdaQuery().eq(JobApplication::getStage, JobStage.INTERVIEW)
        );
        long offerJobs = jobMapper.selectCount(
                Wrappers.<JobApplication>lambdaQuery().eq(JobApplication::getStage, JobStage.OFFER)
        );

        return ApiResponse.ok(new WorkspaceSummary(
                days,
                totalTasks,
                doneTasks,
                parked,
                reviews,
                msDone,
                msTotal,
                msPct,
                notes,
                todayHabitsDone,
                totalHabits,
                totalJobs,
                interviewingJobs,
                offerJobs
        ));
    }
}
