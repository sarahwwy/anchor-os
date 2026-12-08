package com.anchoros.common;

import com.anchoros.inbox.ThoughtRepository;
import com.anchoros.inbox.ThoughtStatus;
import com.anchoros.mainline.FocusTaskRepository;
import com.anchoros.mainline.MainlineGoal;
import com.anchoros.mainline.MainlineService;
import com.anchoros.mainline.TaskStatus;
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
    private final ThoughtRepository thoughtRepository;
    private final DailyReviewRepository reviewRepository;

    public SummaryController(
            MainlineService mainlineService,
            FocusTaskRepository taskRepository,
            ThoughtRepository thoughtRepository,
            DailyReviewRepository reviewRepository
    ) {
        this.mainlineService = mainlineService;
        this.taskRepository = taskRepository;
        this.thoughtRepository = thoughtRepository;
        this.reviewRepository = reviewRepository;
    }

    public record WorkspaceSummary(
            long mainlineDays,
            long todayTotalTasks,
            long todayDoneTasks,
            long parkedThoughts,
            long totalReviews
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

        return ApiResponse.ok(new WorkspaceSummary(days, totalTasks, doneTasks, parked, reviews));
    }
}
