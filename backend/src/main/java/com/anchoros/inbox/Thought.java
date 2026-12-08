package com.anchoros.inbox;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;
import java.time.LocalDate;

/**
 * 思维倾倒箱 / 想法评估与孵化漏斗条目。
 */
@TableName("thoughts")
public class Thought {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String content;
    private ThoughtCategory category = ThoughtCategory.IDEA;
    private ThoughtStatus status = ThoughtStatus.PARKED;
    private Long promotedTaskId;

    // V2.1 想法评估与孵化字段（解决：要不要做 / 如何做）
    private Integer desireScore;
    private Integer valueScore;
    private String effortLevel;
    private String conflictLevel;
    private LocalDate coolingUntil;
    private String decisionOutcome = "UNDECIDED";
    private String dropReason;
    private String goalStatement;
    private String mvpAction;
    private String stopLossRule;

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

    public Integer getDesireScore() {
        return desireScore;
    }

    public void setDesireScore(Integer desireScore) {
        this.desireScore = desireScore;
    }

    public Integer getValueScore() {
        return valueScore;
    }

    public void setValueScore(Integer valueScore) {
        this.valueScore = valueScore;
    }

    public String getEffortLevel() {
        return effortLevel;
    }

    public void setEffortLevel(String effortLevel) {
        this.effortLevel = effortLevel;
    }

    public String getConflictLevel() {
        return conflictLevel;
    }

    public void setConflictLevel(String conflictLevel) {
        this.conflictLevel = conflictLevel;
    }

    public LocalDate getCoolingUntil() {
        return coolingUntil;
    }

    public void setCoolingUntil(LocalDate coolingUntil) {
        this.coolingUntil = coolingUntil;
    }

    public String getDecisionOutcome() {
        return decisionOutcome;
    }

    public void setDecisionOutcome(String decisionOutcome) {
        this.decisionOutcome = decisionOutcome;
    }

    public String getDropReason() {
        return dropReason;
    }

    public void setDropReason(String dropReason) {
        this.dropReason = dropReason;
    }

    public String getGoalStatement() {
        return goalStatement;
    }

    public void setGoalStatement(String goalStatement) {
        this.goalStatement = goalStatement;
    }

    public String getMvpAction() {
        return mvpAction;
    }

    public void setMvpAction(String mvpAction) {
        this.mvpAction = mvpAction;
    }

    public String getStopLossRule() {
        return stopLossRule;
    }

    public void setStopLossRule(String stopLossRule) {
        this.stopLossRule = stopLossRule;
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
