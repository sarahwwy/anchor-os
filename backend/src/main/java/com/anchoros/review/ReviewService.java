package com.anchoros.review;

import com.anchoros.mainline.FocusTask;
import com.anchoros.mainline.FocusTaskRepository;
import com.anchoros.mainline.TaskStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ReviewService {

    private final DailyReviewRepository reviewRepository;
    private final FocusTaskRepository taskRepository;

    public ReviewService(DailyReviewRepository reviewRepository, FocusTaskRepository taskRepository) {
        this.reviewRepository = reviewRepository;
        this.taskRepository = taskRepository;
    }

    public record TrendPoint(
            LocalDate date,
            Integer energyLevel,
            long doneTasks,
            String progressNote,
            String distractionNote
    ) {}

    @Transactional(readOnly = true)
    public Optional<DailyReview> findByDate(LocalDate date) {
        return reviewRepository.findByReviewDate(date != null ? date : LocalDate.now());
    }

    @Transactional(readOnly = true)
    public List<DailyReview> listRecent() {
        return reviewRepository.findTop14ByOrderByReviewDateDesc();
    }

    @Transactional(readOnly = true)
    public List<TrendPoint> getTrend(int days) {
        int span = Math.clamp(days, 7, 30);
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(span - 1L);

        Map<LocalDate, DailyReview> reviewMap = reviewRepository
                .findByReviewDateBetweenOrderByReviewDateAsc(start, today)
                .stream()
                .collect(Collectors.toMap(DailyReview::getReviewDate, Function.identity(), (a, b) -> b));

        Map<LocalDate, Long> doneCountMap = taskRepository
                .findByFocusDateBetweenAndStatus(start, today, TaskStatus.DONE)
                .stream()
                .collect(Collectors.groupingBy(FocusTask::getFocusDate, Collectors.counting()));

        List<TrendPoint> result = new ArrayList<>(span);
        for (int i = 0; i < span; i++) {
            LocalDate d = start.plusDays(i);
            DailyReview rev = reviewMap.get(d);
            result.add(new TrendPoint(
                    d,
                    rev != null ? rev.getEnergyLevel() : null,
                    doneCountMap.getOrDefault(d, 0L),
                    rev != null ? rev.getProgressNote() : "",
                    rev != null ? rev.getDistractionNote() : ""
            ));
        }
        return result;
    }

    @Transactional
    public DailyReview saveOrUpdate(LocalDate date, int energyLevel, String progressNote, String distractionNote) {
        LocalDate target = date != null ? date : LocalDate.now();
        DailyReview review = reviewRepository.findByReviewDate(target).orElseGet(() -> {
            DailyReview r = new DailyReview();
            r.setReviewDate(target);
            return r;
        });
        review.setEnergyLevel(Math.clamp(energyLevel, 1, 5));
        review.setProgressNote(progressNote != null ? progressNote.trim() : "");
        review.setDistractionNote(distractionNote != null ? distractionNote.trim() : "");
        return reviewRepository.save(review);
    }
}
