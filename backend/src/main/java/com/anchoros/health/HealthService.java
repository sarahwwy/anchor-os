package com.anchoros.health;

import com.anchoros.common.ResourceNotFoundException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class HealthService {

    private final HealthProfileMapper profileMapper;
    private final MedicalRecordMapper medicalMapper;
    private final WorkoutLogMapper workoutMapper;
    private final MedicationPlanMapper medPlanMapper;
    private final MedicationLogMapper medLogMapper;

    public HealthService(
            HealthProfileMapper profileMapper,
            MedicalRecordMapper medicalMapper,
            WorkoutLogMapper workoutMapper,
            MedicationPlanMapper medPlanMapper,
            MedicationLogMapper medLogMapper
    ) {
        this.profileMapper = profileMapper;
        this.medicalMapper = medicalMapper;
        this.workoutMapper = workoutMapper;
        this.medPlanMapper = medPlanMapper;
        this.medLogMapper = medLogMapper;
    }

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
            String linkedDisease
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
            LocalDate visitDate,
            String recordType,
            String diseaseName,
            String hospital,
            String department,
            String doctorName,
            Double costAmount,
            String symptoms,
            String diagnosis,
            String medications,
            LocalDate followUpDate,
            String attachmentUrls,
            String notes
    ) {
        Instant now = Instant.now();
        MedicalRecord r = new MedicalRecord();
        r.setVisitDate(visitDate != null ? visitDate : LocalDate.now());
        r.setRecordType(recordType != null && !recordType.isBlank() ? recordType.trim() : "OUTPATIENT");
        r.setDiseaseName(diseaseName != null ? diseaseName.trim() : "");
        r.setHospital(hospital.trim());
        r.setDepartment(department != null ? department.trim() : "");
        r.setDoctorName(doctorName != null ? doctorName.trim() : "");
        r.setCostAmount(costAmount);
        r.setSymptoms(symptoms != null ? symptoms.trim() : "");
        r.setDiagnosis(diagnosis != null ? diagnosis.trim() : "");
        r.setMedications(medications != null ? medications.trim() : "");
        r.setFollowUpDate(followUpDate);
        r.setAttachmentUrls(attachmentUrls != null ? attachmentUrls.trim() : "");
        r.setNotes(notes != null ? notes.trim() : "");
        r.setCreatedAt(now);
        r.setUpdatedAt(now);
        medicalMapper.insert(r);
        return r;
    }

    @Transactional
    public MedicalRecord updateMedicalRecord(
            Long id,
            LocalDate visitDate,
            String recordType,
            String diseaseName,
            String hospital,
            String department,
            String doctorName,
            Double costAmount,
            String symptoms,
            String diagnosis,
            String medications,
            LocalDate followUpDate,
            String attachmentUrls,
            String notes
    ) {
        MedicalRecord r = medicalMapper.selectById(id);
        if (r == null) {
            throw new ResourceNotFoundException("未找到就医记录: " + id);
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
        if (medications != null) r.setMedications(medications.trim());
        r.setFollowUpDate(followUpDate);
        if (attachmentUrls != null) r.setAttachmentUrls(attachmentUrls.trim());
        if (notes != null) r.setNotes(notes.trim());
        r.setUpdatedAt(Instant.now());
        medicalMapper.updateById(r);
        return r;
    }

    @Transactional
    public void deleteMedicalRecord(Long id) {
        if (medicalMapper.deleteById(id) == 0) {
            throw new ResourceNotFoundException("未找到就医记录: " + id);
        }
        // 解除用药方案的外键关联，但保留用户的服药历史
        List<MedicationPlan> linked = medPlanMapper.selectList(
                Wrappers.<MedicationPlan>lambdaQuery().eq(MedicationPlan::getMedicalRecordId, id)
        );
        for (MedicationPlan plan : linked) {
            plan.setMedicalRecordId(null);
            medPlanMapper.updateById(plan);
        }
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
            List<String> slots = parseSlots(p.getRemindTimes());
            List<String> taken = takenMap.getOrDefault(p.getId(), List.of());
            MedicalRecord rec = p.getMedicalRecordId() != null ? recMap.get(p.getMedicalRecordId()) : null;
            result.add(new MedicationPlanView(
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
                            : (rec != null ? rec.getDiagnosis() : null)
            ));
        }
        return result;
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
            return new DoseToggleResult(planId, targetDate, normSlot, false);
        }
        MedicationLog log = new MedicationLog();
        log.setPlanId(planId);
        log.setLogDate(targetDate);
        log.setTimeSlot(normSlot);
        log.setTakenAt(Instant.now());
        medLogMapper.insert(log);
        return new DoseToggleResult(planId, targetDate, normSlot, true);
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

        // 同步最新体重到健康卡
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
