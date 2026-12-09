package com.anchoros.health;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;
import java.time.LocalDate;

/**
 * 长期病程 / 诊疗流水线（串联同一疾病从初诊、检查、治疗、复诊调药到康复随访的完整历程）。
 */
@TableName("medical_cases")
public class MedicalCase {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title; // 病程名称（如：左上第一磨牙根管治疗与全瓷冠、甲状腺结节随访）
    private String stage = "INITIAL"; // INITIAL | TREATING | FOLLOW_UP | RECOVERED
    private String primaryHospital;
    private String primaryDepartment;
    private String primaryDoctor;
    private LocalDate startDate;
    private LocalDate nextFollowUpDate;
    private String summary; // 病史摘要与关键指标变化
    private String attentionNotes; // 长期医嘱、忌口与复查注意事项
    private Instant createdAt;
    private Instant updatedAt;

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

    public String getStage() {
        return stage;
    }

    public void setStage(String stage) {
        this.stage = stage;
    }

    public String getPrimaryHospital() {
        return primaryHospital;
    }

    public void setPrimaryHospital(String primaryHospital) {
        this.primaryHospital = primaryHospital;
    }

    public String getPrimaryDepartment() {
        return primaryDepartment;
    }

    public void setPrimaryDepartment(String primaryDepartment) {
        this.primaryDepartment = primaryDepartment;
    }

    public String getPrimaryDoctor() {
        return primaryDoctor;
    }

    public void setPrimaryDoctor(String primaryDoctor) {
        this.primaryDoctor = primaryDoctor;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getNextFollowUpDate() {
        return nextFollowUpDate;
    }

    public void setNextFollowUpDate(LocalDate nextFollowUpDate) {
        this.nextFollowUpDate = nextFollowUpDate;
    }

    public String getSummary() {
        return summary;
    }

    public void setSummary(String summary) {
        this.summary = summary;
    }

    public String getAttentionNotes() {
        return attentionNotes;
    }

    public void setAttentionNotes(String attentionNotes) {
        this.attentionNotes = attentionNotes;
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
