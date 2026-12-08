package com.anchoros.life;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 生活域 · 习惯按日打卡记录。
 */
@Entity
@Table(name = "habit_checkins", uniqueConstraints = {
        @UniqueConstraint(name = "uk_habit_checkin_day", columnNames = {"habitId", "checkinDate"})
})
public class HabitCheckin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long habitId;

    @Column(nullable = false)
    private LocalDate checkinDate;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getHabitId() {
        return habitId;
    }

    public void setHabitId(Long habitId) {
        this.habitId = habitId;
    }

    public LocalDate getCheckinDate() {
        return checkinDate;
    }

    public void setCheckinDate(LocalDate checkinDate) {
        this.checkinDate = checkinDate;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
