package com.anchoros.review;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DailyReviewRepository extends JpaRepository<DailyReview, Long> {
    Optional<DailyReview> findByReviewDate(LocalDate reviewDate);

    List<DailyReview> findTop14ByOrderByReviewDateDesc();

    List<DailyReview> findByReviewDateBetweenOrderByReviewDateAsc(LocalDate start, LocalDate end);
}
