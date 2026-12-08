package com.anchoros.review;

import com.anchoros.mainline.FocusTask;
import com.anchoros.mainline.FocusTaskMapper;
import com.anchoros.mainline.TaskStatus;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ReviewService {

    private final DailyReviewMapper reviewMapper;
    private final FocusTaskMapper taskMapper;

    public ReviewService(DailyReviewMapper reviewMapper, FocusTaskMapper taskMapper) {
        this.reviewMapper = reviewMapper;
        this.taskMapper = taskMapper;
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
        LocalDate target = date != null ? date : LocalDate.now();
        return Optional.ofNullable(reviewMapper.selectOne(
                Wrappers.<DailyReview>lambdaQuery().eq(DailyReview::getReviewDate, target)
        ));
    }

    @Transactional(readOnly = true)
    public List<DailyReview> listRecent() {
        return reviewMapper.selectList(
                Wrappers.<DailyReview>lambdaQuery()
                        .orderByDesc(DailyReview::getReviewDate)
                        .last("LIMIT 14")
        );
    }

    @Transactional(readOnly = true)
    public List<TrendPoint> getTrend(int days) {
        int span = Math.clamp(days, 7, 30);
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(span - 1L);

        Map<LocalDate, DailyReview> reviewMap = reviewMapper.selectList(
                        Wrappers.<DailyReview>lambdaQuery()
                                .ge(DailyReview::getReviewDate, start)
                                .le(DailyReview::getReviewDate, today)
                                .orderByAsc(DailyReview::getReviewDate)
                )
                .stream()
                .collect(Collectors.toMap(DailyReview::getReviewDate, Function.identity(), (a, b) -> b));

        Map<LocalDate, Long> doneCountMap = taskMapper.selectList(
                        Wrappers.<FocusTask>lambdaQuery()
                                .ge(FocusTask::getFocusDate, start)
                                .le(FocusTask::getFocusDate, today)
                                .eq(FocusTask::getStatus, TaskStatus.DONE)
                )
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
        DailyReview existing = reviewMapper.selectOne(
                Wrappers.<DailyReview>lambdaQuery().eq(DailyReview::getReviewDate, target)
        );
        Instant now = Instant.now();
        if (existing == null) {
            DailyReview review = new DailyReview();
            review.setReviewDate(target);
            review.setEnergyLevel(Math.clamp(energyLevel, 1, 5));
            review.setProgressNote(progressNote != null ? progressNote.trim() : "");
            review.setDistractionNote(distractionNote != null ? distractionNote.trim() : "");
            review.setCreatedAt(now);
            review.setUpdatedAt(now);
            reviewMapper.insert(review);
            return review;
        }
        existing.setEnergyLevel(Math.clamp(energyLevel, 1, 5));
        existing.setProgressNote(progressNote != null ? progressNote.trim() : "");
        existing.setDistractionNote(distractionNote != null ? distractionNote.trim() : "");
        existing.setUpdatedAt(now);
        reviewMapper.updateById(existing);
        return existing;
    }
}
