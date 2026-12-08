package com.anchoros.review;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Service
public class ReviewService {

    private final DailyReviewRepository reviewRepository;

    public ReviewService(DailyReviewRepository reviewRepository) {
        this.reviewRepository = reviewRepository;
    }

    @Transactional(readOnly = true)
    public Optional<DailyReview> findByDate(LocalDate date) {
        return reviewRepository.findByReviewDate(date != null ? date : LocalDate.now());
    }

    @Transactional(readOnly = true)
    public List<DailyReview> listRecent() {
        return reviewRepository.findTop14ByOrderByReviewDateDesc();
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
