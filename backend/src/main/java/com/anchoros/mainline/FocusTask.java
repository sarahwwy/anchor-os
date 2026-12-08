package com.anchoros.mainline;

import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;

/**
 * 每日聚焦主线任务（建议每天 1~3 件可执行小事）。
 */
@Entity
@Table(name = "focus_tasks")
public class FocusTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(length = 500)
    private String notes;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TaskStatus status = TaskStatus.TODO;

    @Column(nullable = false)
    private LocalDate focusDate;

    /** 若由思维倾倒箱一键提拔而来，记录来源 Thought ID */
    private Long sourceThoughtId;

    private Instant completedAt;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = Instant.now();
        if (this.focusDate == null) {
            this.focusDate = LocalDate.now();
        }
        if (this.status == null) {
            this.status = TaskStatus.TODO;
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public LocalDate getFocusDate() {
        return focusDate;
    }

    public void setFocusDate(LocalDate focusDate) {
        this.focusDate = focusDate;
    }

    public Long getSourceThoughtId() {
        return sourceThoughtId;
    }

    public void setSourceThoughtId(Long sourceThoughtId) {
        this.sourceThoughtId = sourceThoughtId;
    }

    public Instant getCompletedAt() {
        return completedAt;
    }

    public void setCompletedAt(Instant completedAt) {
        this.completedAt = completedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
