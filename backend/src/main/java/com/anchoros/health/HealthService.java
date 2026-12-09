package com.anchoros.health;

import com.anchoros.common.ResourceNotFoundException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class HealthService {

    private static final Set<String> CASE_STAGES = Set.of("INITIAL", "TREATING", "FOLLOW_UP", "RECOVERED");
    private static final Set<String> VISIT_STAGES = Set.of("INITIAL", "EXAM", "TREATMENT", "FOLLOW_UP", "RECHECK");

    private final HealthProfileMapper profileMapper;
    private final MedicalCaseMapper caseMapper;
    private final MedicalRecordMapper medicalMapper;
    private final WorkoutLogMapper workoutMapper;
    private final MedicationPlanMapper medPlanMapper;
    private final MedicationLogMapper medLogMapper;
    private final MedicationStockLogMapper medStockLogMapper;
    private final HealthIndicatorMapper indicatorMapper;

    public HealthService(
            HealthProfileMapper profileMapper,
            MedicalCaseMapper caseMapper,
            MedicalRecordMapper medicalMapper,
            WorkoutLogMapper workoutMapper,
            MedicationPlanMapper medPlanMapper,
            MedicationLogMapper medLogMapper,
            MedicationStockLogMapper medStockLogMapper,
            HealthIndicatorMapper indicatorMapper
    ) {
        this.profileMapper = profileMapper;
        this.caseMapper = caseMapper;
        this.medicalMapper = medicalMapper;
        this.workoutMapper = workoutMapper;
        this.medPlanMapper = medPlanMapper;
        this.medLogMapper = medLogMapper;
        this.medStockLogMapper = medStockLogMapper;
        this.indicatorMapper = indicatorMapper;
    }

    public record MedicalCaseDetail(
            Long id,
            String title,
            String stage,
            String primaryHospital,
            String primaryDepartment,
            String primaryDoctor,
            LocalDate startDate,
            LocalDate nextFollowUpDate,
            String summary,
            String attentionNotes,
            int visitCount,
            double totalCost,
            int medicationCount,
            List<MedicalRecord> records
    ) {}

    public record MedicationPlanView(
            Long id,
            Long medicalRecordId,
            String drugName,
            String dosage,
            String frequency,
            String timingNote,
            String remindTimes,
            LocalDate startDate,
            LocalDate endDate,
            boolean active,
            String notes,
            List<String> slots,
            List<String> todayTakenSlots,
            String linkedHospital,
            String linkedDisease,
            BigDecimal stockQuantity,
            String stockUnit,
            BigDecimal dosePerIntake,
            Integer refillThresholdDays,
            LocalDate expiryDate,
            Integer daysLeft,
            LocalDate runOutDate,
            String stockStatus,
            String expiryStatus
    ) {}

    public record DoseToggleResult(Long planId, LocalDate date, String timeSlot, boolean taken) {}

    // ==================== 个人基础健康卡 ====================

    @Transactional
    public HealthProfile getOrCreateProfile() {
        List<HealthProfile> list = profileMapper.selectList(
                Wrappers.<HealthProfile>lambdaQuery().orderByDesc(HealthProfile::getId).last("LIMIT 1")
        );
        if (!list.isEmpty()) {
            return list.getFirst();
        }
        HealthProfile profile = new HealthProfile();
        profile.setBloodType("未知");
        profile.setAllergies("无已知药物过敏");
        profile.setChronicConditions("无");
        profile.setRegularMedications("无");
        profile.setEmergencyContact("");
        profile.setUpdatedAt(Instant.now());
        profileMapper.insert(profile);
        return profile;
    }

    @Transactional
    public HealthProfile updateProfile(
            String bloodType,
            Double heightCm,
            Double weightKg,
            String allergies,
            String chronicConditions,
            String regularMedications,
            String emergencyContact
    ) {
        HealthProfile profile = getOrCreateProfile();
        profile.setBloodType(bloodType != null ? bloodType.trim() : "");
        profile.setHeightCm(heightCm);
        profile.setWeightKg(weightKg);
        profile.setAllergies(allergies != null ? allergies.trim() : "");
        profile.setChronicConditions(chronicConditions != null ? chronicConditions.trim() : "");
        profile.setRegularMedications(regularMedications != null ? regularMedications.trim() : "");
        profile.setEmergencyContact(emergencyContact != null ? emergencyContact.trim() : "");
        profile.setUpdatedAt(Instant.now());
        profileMapper.updateById(profile);
        return profile;
    }

    // ==================== 长期病程 / 诊疗流水线 ====================

    @Transactional(readOnly = true)
    public List<MedicalCaseDetail> listMedicalCases() {
        List<MedicalCase> cases = caseMapper.selectList(null);
        cases.sort(Comparator
                .comparing((MedicalCase c) -> "RECOVERED".equals(c.getStage()))
                .thenComparing(MedicalCase::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder()))
                .thenComparing(MedicalCase::getId, Comparator.reverseOrder()));

        List<MedicalRecord> allRecords = medicalMapper.selectList(
                Wrappers.<MedicalRecord>lambdaQuery()
                        .orderByAsc(MedicalRecord::getVisitDate)
                        .orderByAsc(MedicalRecord::getId)
        );
        Map<Long, List<MedicalRecord>> recordsByCase = allRecords.stream()
                .filter(r -> r.getCaseId() != null)
                .collect(Collectors.groupingBy(MedicalRecord::getCaseId));

        List<MedicationPlan> allPlans = medPlanMapper.selectList(null);
        Map<Long, Long> medCountByRecord = allPlans.stream()
                .filter(p -> p.getMedicalRecordId() != null)
                .collect(Collectors.groupingBy(MedicationPlan::getMedicalRecordId, Collectors.counting()));

        List<MedicalCaseDetail> result = new ArrayList<>();
        for (MedicalCase c : cases) {
            List<MedicalRecord> linked = recordsByCase.getOrDefault(c.getId(), List.of());
            double totalCost = linked.stream()
                    .filter(r -> r.getCostAmount() != null)
                    .mapToDouble(MedicalRecord::getCostAmount)
                    .sum();
            totalCost = Math.round(totalCost * 100.0) / 100.0;
            int medCount = linked.stream()
                    .mapToInt(r -> medCountByRecord.getOrDefault(r.getId(), 0L).intValue())
                    .sum();
            result.add(new MedicalCaseDetail(
                    c.getId(),
                    c.getTitle(),
                    c.getStage(),
                    c.getPrimaryHospital(),
                    c.getPrimaryDepartment(),
                    c.getPrimaryDoctor(),
                    c.getStartDate(),
                    c.getNextFollowUpDate(),
                    c.getSummary(),
                    c.getAttentionNotes(),
                    linked.size(),
                    totalCost,
                    medCount,
                    linked
            ));
        }
        return result;
    }

    @Transactional
    public MedicalCase createMedicalCase(
            String title,
            String stage,
            String primaryHospital,
            String primaryDepartment,
            String primaryDoctor,
            LocalDate startDate,
            LocalDate nextFollowUpDate,
            String summary,
            String attentionNotes
    ) {
        MedicalCase c = new MedicalCase();
        c.setTitle(title.trim());
        String normStage = stage != null ? stage.trim().toUpperCase() : "INITIAL";
        c.setStage(CASE_STAGES.contains(normStage) ? normStage : "INITIAL");
        c.setPrimaryHospital(primaryHospital != null ? primaryHospital.trim() : "");
        c.setPrimaryDepartment(primaryDepartment != null ? primaryDepartment.trim() : "");
        c.setPrimaryDoctor(primaryDoctor != null ? primaryDoctor.trim() : "");
        c.setStartDate(startDate != null ? startDate : LocalDate.now());
        c.setNextFollowUpDate(nextFollowUpDate);
        c.setSummary(summary != null ? summary.trim() : "");
        c.setAttentionNotes(attentionNotes != null ? attentionNotes.trim() : "");
        Instant now = Instant.now();
        c.setCreatedAt(now);
        c.setUpdatedAt(now);
        caseMapper.insert(c);
        return c;
    }

    @Transactional
    public MedicalCase updateMedicalCase(
            Long id,
            String title,
            String stage,
            String primaryHospital,
            String primaryDepartment,
            String primaryDoctor,
            LocalDate startDate,
            LocalDate nextFollowUpDate,
            String summary,
            String attentionNotes
    ) {
        MedicalCase c = caseMapper.selectById(id);
        if (c == null) {
            throw new ResourceNotFoundException("未找到病程记录: " + id);
        }
        if (title != null && !title.isBlank()) c.setTitle(title.trim());
        if (stage != null && CASE_STAGES.contains(stage.trim().toUpperCase())) {
            c.setStage(stage.trim().toUpperCase());
        }
        if (primaryHospital != null) c.setPrimaryHospital(primaryHospital.trim());
        if (primaryDepartment != null) c.setPrimaryDepartment(primaryDepartment.trim());
        if (primaryDoctor != null) c.setPrimaryDoctor(primaryDoctor.trim());
        c.setStartDate(startDate);
        c.setNextFollowUpDate(nextFollowUpDate);
        if (summary != null) c.setSummary(summary.trim());
        if (attentionNotes != null) c.setAttentionNotes(attentionNotes.trim());
        c.setUpdatedAt(Instant.now());
        caseMapper.updateById(c);
        return c;
    }

    @Transactional
    public MedicalCase updateMedicalCaseStage(Long id, String stage) {
        MedicalCase c = caseMapper.selectById(id);
        if (c == null) {
            throw new ResourceNotFoundException("未找到病程记录: " + id);
        }
        String norm = stage != null ? stage.trim().toUpperCase() : "";
        if (!CASE_STAGES.contains(norm)) {
            throw new IllegalArgumentException("不支持的病程阶段: " + stage);
        }
        c.setStage(norm);
        c.setUpdatedAt(Instant.now());
        caseMapper.updateById(c);
        return c;
    }

    @Transactional
    public void deleteMedicalCase(Long id) {
        if (caseMapper.deleteById(id) == 0) {
            throw new ResourceNotFoundException("未找到病程记录: " + id);
        }
        // 仅解除关联，不误删用户的单次就诊历史
        List<MedicalRecord> linked = medicalMapper.selectList(
                Wrappers.<MedicalRecord>lambdaQuery().eq(MedicalRecord::getCaseId, id)
        );
        for (MedicalRecord r : linked) {
            r.setCaseId(null);
            medicalMapper.updateById(r);
        }
        indicatorMapper.update(null, Wrappers.<HealthIndicator>lambdaUpdate()
                .eq(HealthIndicator::getCaseId, id)
                .set(HealthIndicator::getCaseId, null));
    }

    // ==================== 看病就医与体检档案 ====================

    @Transactional(readOnly = true)
    public List<MedicalRecord> listMedicalRecords() {
        return medicalMapper.selectList(
                Wrappers.<MedicalRecord>lambdaQuery()
                        .orderByDesc(MedicalRecord::getVisitDate)
                        .orderByDesc(MedicalRecord::getId)
        );
    }

    @Transactional
    public MedicalRecord createMedicalRecord(
            Long caseId,
            String visitStage,
            LocalDate visitDate,
            String recordType,
            String diseaseName,
            String hospital,
            String department,
            String doctorName,
            Double costAmount,
            String symptoms,
            String diagnosis,
            String keyIndicators,
            String medications,
            LocalDate followUpDate,
            String attachmentUrls,
            String notes
    ) {
        Instant now = Instant.now();
        MedicalRecord r = new MedicalRecord();
        r.setCaseId(caseId);
        String normVisitStage = visitStage != null ? visitStage.trim().toUpperCase() : "INITIAL";
        r.setVisitStage(VISIT_STAGES.contains(normVisitStage) ? normVisitStage : "INITIAL");
        r.setVisitDate(visitDate != null ? visitDate : LocalDate.now());
        r.setRecordType(recordType != null && !recordType.isBlank() ? recordType.trim() : "OUTPATIENT");
        r.setDiseaseName(diseaseName != null ? diseaseName.trim() : "");
        r.setHospital(hospital.trim());
        r.setDepartment(department != null ? department.trim() : "");
        r.setDoctorName(doctorName != null ? doctorName.trim() : "");
        r.setCostAmount(costAmount);
        r.setSymptoms(symptoms != null ? symptoms.trim() : "");
        r.setDiagnosis(diagnosis != null ? diagnosis.trim() : "");
        r.setKeyIndicators(keyIndicators != null ? keyIndicators.trim() : "");
        r.setMedications(medications != null ? medications.trim() : "");
        r.setFollowUpDate(followUpDate);
        r.setAttachmentUrls(attachmentUrls != null ? attachmentUrls.trim() : "");
        r.setNotes(notes != null ? notes.trim() : "");
        r.setCreatedAt(now);
        r.setUpdatedAt(now);
        medicalMapper.insert(r);

        syncParentCaseAfterVisit(r);
        return r;
    }

    @Transactional
    public MedicalRecord updateMedicalRecord(
            Long id,
            Long caseId,
            String visitStage,
            LocalDate visitDate,
            String recordType,
            String diseaseName,
            String hospital,
            String department,
            String doctorName,
            Double costAmount,
            String symptoms,
            String diagnosis,
            String keyIndicators,
            String medications,
            LocalDate followUpDate,
            String attachmentUrls,
            String notes
    ) {
        MedicalRecord r = medicalMapper.selectById(id);
        if (r == null) {
            throw new ResourceNotFoundException("未找到就医记录: " + id);
        }
        r.setCaseId(caseId);
        if (visitStage != null && VISIT_STAGES.contains(visitStage.trim().toUpperCase())) {
            r.setVisitStage(visitStage.trim().toUpperCase());
        }
        if (visitDate != null) r.setVisitDate(visitDate);
        if (recordType != null && !recordType.isBlank()) r.setRecordType(recordType.trim());
        if (diseaseName != null) r.setDiseaseName(diseaseName.trim());
        if (hospital != null && !hospital.isBlank()) r.setHospital(hospital.trim());
        if (department != null) r.setDepartment(department.trim());
        if (doctorName != null) r.setDoctorName(doctorName.trim());
        r.setCostAmount(costAmount);
        if (symptoms != null) r.setSymptoms(symptoms.trim());
        if (diagnosis != null) r.setDiagnosis(diagnosis.trim());
        if (keyIndicators != null) r.setKeyIndicators(keyIndicators.trim());
        if (medications != null) r.setMedications(medications.trim());
        r.setFollowUpDate(followUpDate);
        if (attachmentUrls != null) r.setAttachmentUrls(attachmentUrls.trim());
        if (notes != null) r.setNotes(notes.trim());
        r.setUpdatedAt(Instant.now());
        medicalMapper.updateById(r);

        syncParentCaseAfterVisit(r);
        return r;
    }

    private void syncParentCaseAfterVisit(MedicalRecord r) {
        if (r.getCaseId() == null) return;
        MedicalCase parent = caseMapper.selectById(r.getCaseId());
        if (parent == null) return;
        if (r.getFollowUpDate() != null) {
            parent.setNextFollowUpDate(r.getFollowUpDate());
        }
        if (parent.getStartDate() == null && r.getVisitDate() != null) {
            parent.setStartDate(r.getVisitDate());
        }
        if ("INITIAL".equals(parent.getStage())) {
            if ("TREATMENT".equals(r.getVisitStage())) {
                parent.setStage("TREATING");
            } else if ("FOLLOW_UP".equals(r.getVisitStage())) {
                parent.setStage("FOLLOW_UP");
            }
        }
        parent.setUpdatedAt(Instant.now());
        caseMapper.updateById(parent);
    }

    @Transactional
    public void deleteMedicalRecord(Long id) {
        if (medicalMapper.deleteById(id) == 0) {
            throw new ResourceNotFoundException("未找到就医记录: " + id);
        }
        List<MedicationPlan> linked = medPlanMapper.selectList(
                Wrappers.<MedicationPlan>lambdaQuery().eq(MedicationPlan::getMedicalRecordId, id)
        );
        for (MedicationPlan plan : linked) {
            plan.setMedicalRecordId(null);
            medPlanMapper.updateById(plan);
        }
        indicatorMapper.update(null, Wrappers.<HealthIndicator>lambdaUpdate()
                .eq(HealthIndicator::getRecordId, id)
                .set(HealthIndicator::getRecordId, null));
    }

    // ==================== 结构化处方用药与每日服药打卡 ====================

    @Transactional(readOnly = true)
    public List<MedicationPlanView> listMedicationPlans(LocalDate date) {
        LocalDate target = date != null ? date : LocalDate.now();
        List<MedicationPlan> plans = medPlanMapper.selectList(
                Wrappers.<MedicationPlan>lambdaQuery()
                        .orderByDesc(MedicationPlan::isActive)
                        .orderByDesc(MedicationPlan::getId)
        );
        List<MedicationLog> logs = medLogMapper.selectList(
                Wrappers.<MedicationLog>lambdaQuery().eq(MedicationLog::getLogDate, target)
        );
        Map<Long, List<String>> takenMap = logs.stream()
                .collect(Collectors.groupingBy(
                        MedicationLog::getPlanId,
                        Collectors.mapping(MedicationLog::getTimeSlot, Collectors.toList())
                ));
        Map<Long, MedicalRecord> recMap = medicalMapper.selectList(null).stream()
                .collect(Collectors.toMap(MedicalRecord::getId, m -> m, (a, b) -> a));

        List<MedicationPlanView> result = new ArrayList<>();
        for (MedicationPlan p : plans) {
            result.add(toPlanView(p, takenMap.getOrDefault(p.getId(), List.of()), recMap));
        }
        return result;
    }

    private MedicationPlanView toPlanView(MedicationPlan p, List<String> taken, Map<Long, MedicalRecord> recMap) {
        List<String> slots = parseSlots(p.getRemindTimes());
        MedicalRecord rec = p.getMedicalRecordId() != null ? recMap.get(p.getMedicalRecordId()) : null;

        BigDecimal dosePerIntake = (p.getDosePerIntake() != null && p.getDosePerIntake().compareTo(BigDecimal.ZERO) > 0)
                ? p.getDosePerIntake()
                : BigDecimal.ONE;
        int threshold = p.getRefillThresholdDays() != null ? p.getRefillThresholdDays() : 7;

        Integer daysLeft = null;
        LocalDate runOutDate = null;
        String stockStatus = "UNMANAGED";
        if (p.getStockQuantity() != null) {
            BigDecimal qty = p.getStockQuantity().max(BigDecimal.ZERO);
            if (qty.compareTo(BigDecimal.ZERO) <= 0) {
                daysLeft = 0;
                runOutDate = LocalDate.now();
                stockStatus = "EMPTY";
            } else {
                int dailySlots = Math.max(1, slots.size());
                BigDecimal dailyDose = dosePerIntake.multiply(BigDecimal.valueOf(dailySlots));
                daysLeft = qty.divide(dailyDose, 0, RoundingMode.FLOOR).intValue();
                runOutDate = LocalDate.now().plusDays(daysLeft);
                stockStatus = daysLeft <= threshold ? "LOW" : "OK";
            }
        }

        String expiryStatus = "NONE";
        if (p.getExpiryDate() != null) {
            LocalDate today = LocalDate.now();
            if (p.getExpiryDate().isBefore(today)) {
                expiryStatus = "EXPIRED";
            } else if (!p.getExpiryDate().isAfter(today.plusDays(30))) {
                expiryStatus = "EXPIRING";
            } else {
                expiryStatus = "OK";
            }
        }

        return new MedicationPlanView(
                p.getId(),
                p.getMedicalRecordId(),
                p.getDrugName(),
                p.getDosage(),
                p.getFrequency(),
                p.getTimingNote(),
                p.getRemindTimes(),
                p.getStartDate(),
                p.getEndDate(),
                p.isActive(),
                p.getNotes(),
                slots,
                taken,
                rec != null ? rec.getHospital() : null,
                rec != null && rec.getDiseaseName() != null && !rec.getDiseaseName().isBlank()
                        ? rec.getDiseaseName()
                        : (rec != null ? rec.getDiagnosis() : null),
                p.getStockQuantity(),
                p.getStockUnit(),
                dosePerIntake,
                threshold,
                p.getExpiryDate(),
                daysLeft,
                runOutDate,
                stockStatus,
                expiryStatus
        );
    }

    @Transactional
    public MedicationPlan createMedicationPlan(
            Long medicalRecordId,
            String drugName,
            String dosage,
            String frequency,
            String timingNote,
            String remindTimes,
            LocalDate startDate,
            LocalDate endDate,
            Boolean active,
            String notes
    ) {
        return createMedicationPlan(medicalRecordId, drugName, dosage, frequency, timingNote,
                remindTimes, startDate, endDate, active, notes, null, null, null, null, null);
    }

    @Transactional
    public MedicationPlan createMedicationPlan(
            Long medicalRecordId,
            String drugName,
            String dosage,
            String frequency,
            String timingNote,
            String remindTimes,
            LocalDate startDate,
            LocalDate endDate,
            Boolean active,
            String notes,
            BigDecimal stockQuantity,
            String stockUnit,
            BigDecimal dosePerIntake,
            Integer refillThresholdDays,
            LocalDate expiryDate
    ) {
        MedicationPlan p = new MedicationPlan();
        p.setMedicalRecordId(medicalRecordId);
        p.setDrugName(drugName.trim());
        p.setDosage(dosage != null ? dosage.trim() : "");
        p.setFrequency(frequency != null ? frequency.trim() : "");
        p.setTimingNote(timingNote != null ? timingNote.trim() : "");
        p.setRemindTimes(remindTimes != null ? remindTimes.trim() : "");
        p.setStartDate(startDate != null ? startDate : LocalDate.now());
        p.setEndDate(endDate);
        p.setActive(active == null || active);
        p.setNotes(notes != null ? notes.trim() : "");
        p.setStockQuantity(stockQuantity != null ? stockQuantity.max(BigDecimal.ZERO) : null);
        p.setStockUnit(stockUnit != null && !stockUnit.isBlank() ? stockUnit.trim() : null);
        p.setDosePerIntake(dosePerIntake != null && dosePerIntake.compareTo(BigDecimal.ZERO) > 0
                ? dosePerIntake : BigDecimal.ONE);
        p.setRefillThresholdDays(refillThresholdDays != null && refillThresholdDays >= 0
                ? refillThresholdDays : 7);
        p.setExpiryDate(expiryDate);
        Instant now = Instant.now();
        p.setCreatedAt(now);
        p.setUpdatedAt(now);
        medPlanMapper.insert(p);
        return p;
    }

    @Transactional
    public MedicationPlan updateMedicationPlan(
            Long id,
            Long medicalRecordId,
            String drugName,
            String dosage,
            String frequency,
            String timingNote,
            String remindTimes,
            LocalDate startDate,
            LocalDate endDate,
            Boolean active,
            String notes
    ) {
        return updateMedicationPlan(id, medicalRecordId, drugName, dosage, frequency, timingNote,
                remindTimes, startDate, endDate, active, notes, null, null, null, null, null);
    }

    @Transactional
    public MedicationPlan updateMedicationPlan(
            Long id,
            Long medicalRecordId,
            String drugName,
            String dosage,
            String frequency,
            String timingNote,
            String remindTimes,
            LocalDate startDate,
            LocalDate endDate,
            Boolean active,
            String notes,
            BigDecimal stockQuantity,
            String stockUnit,
            BigDecimal dosePerIntake,
            Integer refillThresholdDays,
            LocalDate expiryDate
    ) {
        MedicationPlan p = medPlanMapper.selectById(id);
        if (p == null) {
            throw new ResourceNotFoundException("未找到用药方案: " + id);
        }
        p.setMedicalRecordId(medicalRecordId);
        if (drugName != null && !drugName.isBlank()) p.setDrugName(drugName.trim());
        if (dosage != null) p.setDosage(dosage.trim());
        if (frequency != null) p.setFrequency(frequency.trim());
        if (timingNote != null) p.setTimingNote(timingNote.trim());
        if (remindTimes != null) p.setRemindTimes(remindTimes.trim());
        p.setStartDate(startDate);
        p.setEndDate(endDate);
        if (active != null) p.setActive(active);
        if (notes != null) p.setNotes(notes.trim());
        if (stockQuantity != null) {
            p.setStockQuantity(stockQuantity.max(BigDecimal.ZERO));
        }
        if (stockUnit != null) {
            p.setStockUnit(stockUnit.isBlank() ? null : stockUnit.trim());
        }
        if (dosePerIntake != null && dosePerIntake.compareTo(BigDecimal.ZERO) > 0) {
            p.setDosePerIntake(dosePerIntake);
        }
        if (refillThresholdDays != null && refillThresholdDays >= 0) {
            p.setRefillThresholdDays(refillThresholdDays);
        }
        p.setExpiryDate(expiryDate);
        p.setUpdatedAt(Instant.now());
        medPlanMapper.updateById(p);
        return p;
    }

    @Transactional
    public void deleteMedicationPlan(Long id) {
        if (medPlanMapper.deleteById(id) == 0) {
            throw new ResourceNotFoundException("未找到用药方案: " + id);
        }
        medLogMapper.delete(Wrappers.<MedicationLog>lambdaQuery().eq(MedicationLog::getPlanId, id));
        medStockLogMapper.delete(Wrappers.<MedicationStockLog>lambdaQuery().eq(MedicationStockLog::getPlanId, id));
    }

    @Transactional
    public DoseToggleResult toggleMedicationDose(Long planId, String slot, LocalDate date) {
        MedicationPlan p = medPlanMapper.selectById(planId);
        if (p == null) {
            throw new ResourceNotFoundException("未找到用药方案: " + planId);
        }
        LocalDate targetDate = date != null ? date : LocalDate.now();
        String normSlot = (slot != null && !slot.isBlank()) ? slot.trim() : "全天";
        MedicationLog existing = medLogMapper.selectOne(
                Wrappers.<MedicationLog>lambdaQuery()
                        .eq(MedicationLog::getPlanId, planId)
                        .eq(MedicationLog::getLogDate, targetDate)
                        .eq(MedicationLog::getTimeSlot, normSlot)
        );
        if (existing != null) {
            medLogMapper.deleteById(existing.getId());
            MedicationStockLog stockLog = medStockLogMapper.selectOne(
                    Wrappers.<MedicationStockLog>lambdaQuery()
                            .eq(MedicationStockLog::getMedicationLogId, existing.getId()));
            if (stockLog != null) {
                if (p.getStockQuantity() != null) {
                    p.setStockQuantity(p.getStockQuantity().add(stockLog.getQuantity().abs()));
                    p.setUpdatedAt(Instant.now());
                    medPlanMapper.updateById(p);
                }
                medStockLogMapper.deleteById(stockLog.getId());
            }
            return new DoseToggleResult(planId, targetDate, normSlot, false);
        }
        MedicationLog log = new MedicationLog();
        log.setPlanId(planId);
        log.setLogDate(targetDate);
        log.setTimeSlot(normSlot);
        log.setTakenAt(Instant.now());
        medLogMapper.insert(log);

        if (p.getStockQuantity() != null) {
            BigDecimal dose = (p.getDosePerIntake() != null && p.getDosePerIntake().compareTo(BigDecimal.ZERO) > 0)
                    ? p.getDosePerIntake()
                    : BigDecimal.ONE;
            BigDecimal current = p.getStockQuantity().max(BigDecimal.ZERO);
            BigDecimal consumed = current.min(dose);
            p.setStockQuantity(current.subtract(consumed).max(BigDecimal.ZERO));
            p.setUpdatedAt(Instant.now());
            medPlanMapper.updateById(p);

            if (consumed.compareTo(BigDecimal.ZERO) > 0) {
                MedicationStockLog sl = new MedicationStockLog();
                sl.setPlanId(planId);
                sl.setChangeType("CONSUME");
                sl.setQuantity(consumed.negate());
                sl.setLogDate(targetDate);
                sl.setNote("服药打卡 (" + normSlot + ")");
                sl.setMedicationLogId(log.getId());
                sl.setCreatedAt(Instant.now());
                medStockLogMapper.insert(sl);
            }
        }
        return new DoseToggleResult(planId, targetDate, normSlot, true);
    }

    @Transactional
    public MedicationPlanView adjustMedicationStock(
            Long planId,
            String changeType,
            BigDecimal quantity,
            LocalDate date,
            String note
    ) {
        MedicationPlan p = medPlanMapper.selectById(planId);
        if (p == null) {
            throw new ResourceNotFoundException("未找到用药方案: " + planId);
        }
        if (quantity == null) {
            throw new IllegalArgumentException("数量不能为空");
        }
        String type = changeType == null ? "PURCHASE" : changeType.trim().toUpperCase(Locale.ROOT);
        BigDecimal current = p.getStockQuantity() == null ? BigDecimal.ZERO : p.getStockQuantity().max(BigDecimal.ZERO);
        BigDecimal newStock;
        BigDecimal logQty;

        if ("PURCHASE".equals(type)) {
            if (quantity.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("补货数量必须大于 0");
            }
            newStock = current.add(quantity);
            logQty = quantity;
        } else if ("ADJUST".equals(type)) {
            if (quantity.compareTo(BigDecimal.ZERO) < 0) {
                throw new IllegalArgumentException("盘点库存不能为负数");
            }
            newStock = quantity;
            logQty = quantity.subtract(current);
        } else {
            throw new IllegalArgumentException("不支持的库存变动类型: " + changeType);
        }

        p.setStockQuantity(newStock);
        p.setLastRefillAlertDate(null);
        p.setUpdatedAt(Instant.now());
        medPlanMapper.updateById(p);

        MedicationStockLog sl = new MedicationStockLog();
        sl.setPlanId(planId);
        sl.setChangeType(type);
        sl.setQuantity(logQty);
        sl.setLogDate(date != null ? date : LocalDate.now());
        sl.setNote(note != null ? note.trim() : ("PURCHASE".equals(type) ? "补货入库" : "盘点校正"));
        sl.setCreatedAt(Instant.now());
        medStockLogMapper.insert(sl);

        Map<Long, MedicalRecord> recMap = new HashMap<>();
        if (p.getMedicalRecordId() != null) {
            MedicalRecord rec = medicalMapper.selectById(p.getMedicalRecordId());
            if (rec != null) recMap.put(rec.getId(), rec);
        }
        return toPlanView(p, List.of(), recMap);
    }

    @Transactional(readOnly = true)
    public List<MedicationStockLog> listStockLogs(Long planId) {
        if (medPlanMapper.selectById(planId) == null) {
            throw new ResourceNotFoundException("未找到用药方案: " + planId);
        }
        return medStockLogMapper.selectList(
                Wrappers.<MedicationStockLog>lambdaQuery()
                        .eq(MedicationStockLog::getPlanId, planId)
                        .orderByDesc(MedicationStockLog::getLogDate)
                        .orderByDesc(MedicationStockLog::getId));
    }

    public static List<String> parseSlots(String remindTimes) {
        if (remindTimes == null || remindTimes.isBlank()) {
            return List.of("全天");
        }
        List<String> list = Arrays.stream(remindTimes.split("[,，\\s]+"))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .distinct()
                .toList();
        return list.isEmpty() ? List.of("全天") : list;
    }

    // ==================== 运动与体征记录 ====================

    @Transactional(readOnly = true)
    public List<WorkoutLog> listWorkouts() {
        return workoutMapper.selectList(
                Wrappers.<WorkoutLog>lambdaQuery()
                        .orderByDesc(WorkoutLog::getWorkoutDate)
                        .orderByDesc(WorkoutLog::getId)
        );
    }

    @Transactional
    public WorkoutLog createWorkout(
            LocalDate workoutDate,
            String sportType,
            int durationMinutes,
            String intensity,
            Integer calories,
            Double weightKg,
            String feeling
    ) {
        WorkoutLog log = new WorkoutLog();
        log.setWorkoutDate(workoutDate != null ? workoutDate : LocalDate.now());
        log.setSportType(sportType.trim());
        log.setDurationMinutes(Math.max(1, durationMinutes));
        log.setIntensity(intensity != null && !intensity.isBlank() ? intensity.trim() : "MEDIUM");
        log.setCalories(calories);
        log.setWeightKg(weightKg);
        log.setFeeling(feeling != null ? feeling.trim() : "");
        log.setCreatedAt(Instant.now());
        workoutMapper.insert(log);

        if (weightKg != null && weightKg > 20 && weightKg < 300) {
            HealthProfile profile = getOrCreateProfile();
            profile.setWeightKg(weightKg);
            profile.setUpdatedAt(Instant.now());
            profileMapper.updateById(profile);
        }
        return log;
    }

    @Transactional
    public void deleteWorkout(Long id) {
        if (workoutMapper.deleteById(id) == 0) {
            throw new ResourceNotFoundException("未找到运动记录: " + id);
        }
    }
}
