package com.anchoros.mainline;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;
import java.time.LocalDate;

/**
 * 每日聚焦主线任务（建议每天 1~3 件可执行小事）。
 */
@TableName("focus_tasks")
public class FocusTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;
    private String notes;
    private TaskStatus status = TaskStatus.TODO;
    private LocalDate focusDate;
    private Long sourceThoughtId;
    private String originLabel = "今日规划";
    private int estimatedPomodoros = 1;
    private int completedPomodoros = 0;
    private Instant completedAt;
    private Instant createdAt;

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

    public String getOriginLabel() {
        return originLabel;
    }

    public void setOriginLabel(String originLabel) {
        this.originLabel = originLabel;
    }

    public int getEstimatedPomodoros() {
        return estimatedPomodoros;
    }

    public void setEstimatedPomodoros(int estimatedPomodoros) {
        this.estimatedPomodoros = estimatedPomodoros;
    }

    public int getCompletedPomodoros() {
        return completedPomodoros;
    }

    public void setCompletedPomodoros(int completedPomodoros) {
        this.completedPomodoros = completedPomodoros;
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

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }
}
