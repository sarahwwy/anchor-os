package com.anchoros.inbox;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;

/**
 * 思维倾倒箱 / 想法停车场条目。
 */
@TableName("thoughts")
public class Thought {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String content;
    private ThoughtCategory category = ThoughtCategory.IDEA;
    private ThoughtStatus status = ThoughtStatus.PARKED;
    private Long promotedTaskId;
    private Instant createdAt;
    private Instant updatedAt;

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

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(Instant updatedAt) {
        this.updatedAt = updatedAt;
    }
}
