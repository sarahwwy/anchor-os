package com.anchoros.health;

import com.anchoros.common.ResourceNotFoundException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
public class HealthService {

    private final HealthProfileMapper profileMapper;
    private final MedicalRecordMapper medicalMapper;
    private final WorkoutLogMapper workoutMapper;

    public HealthService(
            HealthProfileMapper profileMapper,
            MedicalRecordMapper medicalMapper,
            WorkoutLogMapper workoutMapper
    ) {
        this.profileMapper = profileMapper;
        this.medicalMapper = medicalMapper;
        this.workoutMapper = workoutMapper;
    }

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
            String hospital,
            String department,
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
        r.setHospital(hospital.trim());
        r.setDepartment(department != null ? department.trim() : "");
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
            String hospital,
            String department,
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
        if (hospital != null && !hospital.isBlank()) r.setHospital(hospital.trim());
        if (department != null) r.setDepartment(department.trim());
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
