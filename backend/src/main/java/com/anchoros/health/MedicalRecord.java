package com.anchoros.health;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.time.Instant;
import java.time.LocalDate;

/**
 * 看病就医与体检记录（支持关联长期病程流水线、就诊阶段、关键指标、医院/医生/处方与附件）。
 */
@TableName("medical_records")
public class MedicalRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long caseId; // 可选关联长期病程流水线 ID
    private String visitStage = "INITIAL"; // INITIAL(初诊) | EXAM(检查) | TREATMENT(治疗) | FOLLOW_UP(复诊) | RECHECK(结案复查)
    private LocalDate visitDate;
    private String recordType = "OUTPATIENT"; // OUTPATIENT | CHECKUP | DENTAL | OTHER
    private String diseaseName; // 看什么病（如：急性咽喉炎、年度体检）
    private String hospital;
    private String department;
    private String doctorName; // 主治医生
    private Double costAmount; // 本次花费（元，可选）
    private String symptoms;
    private String diagnosis;
    private String keyIndicators; // 本次关键化验/影像指标（便于病程对比）
    private String medications; // 处方与医嘱摘要
    private LocalDate followUpDate;
    private String attachmentUrls; // 逗号分隔的附件 URL
    private String notes;
    private Instant createdAt;
    private Instant updatedAt;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getCaseId() {
        return caseId;
    }

    public void setCaseId(Long caseId) {
        this.caseId = caseId;
    }

    public String getVisitStage() {
        return visitStage;
    }

    public void setVisitStage(String visitStage) {
        this.visitStage = visitStage;
    }

    public LocalDate getVisitDate() {
        return visitDate;
    }

    public void setVisitDate(LocalDate visitDate) {
        this.visitDate = visitDate;
    }

    public String getRecordType() {
        return recordType;
    }

    public void setRecordType(String recordType) {
        this.recordType = recordType;
    }

    public String getDiseaseName() {
        return diseaseName;
    }

    public void setDiseaseName(String diseaseName) {
        this.diseaseName = diseaseName;
    }

    public String getHospital() {
        return hospital;
    }

    public void setHospital(String hospital) {
        this.hospital = hospital;
    }

    public String getDepartment() {
        return department;
    }

    public void setDepartment(String department) {
        this.department = department;
    }

    public String getDoctorName() {
        return doctorName;
    }

    public void setDoctorName(String doctorName) {
        this.doctorName = doctorName;
    }

    public Double getCostAmount() {
        return costAmount;
    }

    public void setCostAmount(Double costAmount) {
        this.costAmount = costAmount;
    }

    public String getSymptoms() {
        return symptoms;
    }

    public void setSymptoms(String symptoms) {
        this.symptoms = symptoms;
    }

    public String getDiagnosis() {
        return diagnosis;
    }

    public void setDiagnosis(String diagnosis) {
        this.diagnosis = diagnosis;
    }

    public String getKeyIndicators() {
        return keyIndicators;
    }

    public void setKeyIndicators(String keyIndicators) {
        this.keyIndicators = keyIndicators;
    }

    public String getMedications() {
        return medications;
    }

    public void setMedications(String medications) {
        this.medications = medications;
    }

    public LocalDate getFollowUpDate() {
        return followUpDate;
    }

    public void setFollowUpDate(LocalDate followUpDate) {
        this.followUpDate = followUpDate;
    }

    public String getAttachmentUrls() {
        return attachmentUrls;
    }

    public void setAttachmentUrls(String attachmentUrls) {
        this.attachmentUrls = attachmentUrls;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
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
