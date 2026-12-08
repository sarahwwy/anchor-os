package com.anchoros.common;

import com.anchoros.inbox.KnowledgeNoteRepository;
import com.anchoros.inbox.ThoughtRepository;
import com.anchoros.inbox.ThoughtStatus;
import com.anchoros.life.HabitCheckinRepository;
import com.anchoros.life.HabitRepository;
import com.anchoros.mainline.FocusTaskRepository;
import com.anchoros.mainline.MainlineGoal;
import com.anchoros.mainline.MainlineService;
import com.anchoros.mainline.MilestoneStepRepository;
import com.anchoros.mainline.TaskStatus;
import com.anchoros.pipeline.JobApplicationRepository;
import com.anchoros.pipeline.JobStage;
import com.anchoros.review.DailyReviewRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

@RestController
@RequestMapping("/api/summary")
public class SummaryController {

    private final MainlineService mainlineService;
    private final FocusTaskRepository taskRepository;
    private final MilestoneStepRepository stepRepository;
    private final ThoughtRepository thoughtRepository;
    private final KnowledgeNoteRepository noteRepository;
    private final HabitRepository habitRepository;
    private final HabitCheckinRepository habitCheckinRepository;
    private final JobApplicationRepository jobRepository;
    private final DailyReviewRepository reviewRepository;

    public SummaryController(
            MainlineService mainlineService,
            FocusTaskRepository taskRepository,
            MilestoneStepRepository stepRepository,
            ThoughtRepository thoughtRepository,
            KnowledgeNoteRepository noteRepository,
            HabitRepository habitRepository,
            HabitCheckinRepository habitCheckinRepository,
            JobApplicationRepository jobRepository,
            DailyReviewRepository reviewRepository
    ) {
        this.mainlineService = mainlineService;
        this.taskRepository = taskRepository;
        this.stepRepository = stepRepository;
        this.thoughtRepository = thoughtRepository;
        this.noteRepository = noteRepository;
        this.habitRepository = habitRepository;
        this.habitCheckinRepository = habitCheckinRepository;
        this.jobRepository = jobRepository;
        this.reviewRepository = reviewRepository;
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
        long totalTasks = taskRepository.countByFocusDate(today);
        long doneTasks = taskRepository.countByFocusDateAndStatus(today, TaskStatus.DONE);
        long parked = thoughtRepository.countByStatus(ThoughtStatus.PARKED);
        long reviews = reviewRepository.count();

        long msTotal = stepRepository.count();
        long msDone = stepRepository.countByDoneTrue();
        int msPct = msTotal == 0 ? 0 : (int) Math.round((msDone * 100.0) / msTotal);

        long notes = noteRepository.count();
        long totalHabits = habitRepository.count();
        long todayHabitsDone = habitCheckinRepository.countByCheckinDate(today);
        long totalJobs = jobRepository.count();
        long interviewingJobs = jobRepository.countByStage(JobStage.INTERVIEW);
        long offerJobs = jobRepository.countByStage(JobStage.OFFER);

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
