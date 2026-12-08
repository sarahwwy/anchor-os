package com.anchoros.review;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 每日极简复盘：精力状态 + 今日推进 + 今日岔路觉察。
 */
@Entity
@Table(name = "daily_reviews", uniqueConstraints = {
        @UniqueConstraint(name = "uk_daily_review_date", columnNames = "reviewDate")
})
public class DailyReview {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private LocalDate reviewDate;

    /** 精力与情绪状态：1（很疲惫）到 5（电量充足） */
    @Column(nullable = false)
    private int energyLevel = 3;

    @Column(length = 1000)
    private String progressNote;

    @Column(length = 1000)
    private String distractionNote;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.reviewDate == null) {
            this.reviewDate = LocalDate.now();
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public LocalDate getReviewDate() {
        return reviewDate;
    }

    public void setReviewDate(LocalDate reviewDate) {
        this.reviewDate = reviewDate;
    }

    public int getEnergyLevel() {
        return energyLevel;
    }

    public void setEnergyLevel(int energyLevel) {
        this.energyLevel = energyLevel;
    }

    public String getProgressNote() {
        return progressNote;
    }

    public void setProgressNote(String progressNote) {
        this.progressNote = progressNote;
    }

    public String getDistractionNote() {
        return distractionNote;
    }

    public void setDistractionNote(String distractionNote) {
        this.distractionNote = distractionNote;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
