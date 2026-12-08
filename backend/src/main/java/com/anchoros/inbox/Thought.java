package com.anchoros.inbox;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 思维倾倒箱 / 想法停车场条目。
 */
@Entity
@Table(name = "thoughts")
public class Thought {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 1000)
    private String content;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ThoughtCategory category = ThoughtCategory.IDEA;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ThoughtStatus status = ThoughtStatus.PARKED;

    /** 如果一键提拔为主线聚焦任务，记录对应 FocusTask ID */
    private Long promotedTaskId;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.category == null) {
            this.category = ThoughtCategory.IDEA;
        }
        if (this.status == null) {
            this.status = ThoughtStatus.PARKED;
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

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public ThoughtCategory getCategory() {
        return category;
    }

    public void setCategory(ThoughtCategory category) {
        this.category = category;
    }

    public ThoughtStatus getStatus() {
        return status;
    }

    public void setStatus(ThoughtStatus status) {
        this.status = status;
    }

    public Long getPromotedTaskId() {
        return promotedTaskId;
    }

    public void setPromotedTaskId(Long promotedTaskId) {
        this.promotedTaskId = promotedTaskId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
