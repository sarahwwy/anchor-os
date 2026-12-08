package com.anchoros.inbox;

import jakarta.persistence.*;
import java.time.Instant;

/**
 * 思维域 · 知识沉淀卡片（从零散想法提炼出的可复用结构化结论）。
 */
@Entity
@Table(name = "knowledge_notes")
public class KnowledgeNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String title;

    @Column(nullable = false, length = 40)
    private String tag = "知识沉淀";

    @Column(nullable = false, length = 4000)
    private String content = "";

    private Long sourceThoughtId;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        if (this.tag == null || this.tag.isBlank()) {
            this.tag = "知识沉淀";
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

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getTag() {
        return tag;
    }

    public void setTag(String tag) {
        this.tag = tag;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public Long getSourceThoughtId() {
        return sourceThoughtId;
    }

    public void setSourceThoughtId(Long sourceThoughtId) {
        this.sourceThoughtId = sourceThoughtId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
