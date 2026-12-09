package com.anchoros.health;

import com.anchoros.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final HealthService healthService;

    public HealthController(HealthService healthService) {
        this.healthService = healthService;
    }

    public record UpdateProfileRequest(
            @Size(max = 16) String bloodType,
            Double heightCm,
            Double weightKg,
            @Size(max = 500) String allergies,
            @Size(max = 500) String chronicConditions,
            @Size(max = 500) String regularMedications,
            @Size(max = 120) String emergencyContact
    ) {}

    public record SaveCaseRequest(
            @NotBlank(message = "病程名称不能为空") @Size(max = 140) String title,
            @Size(max = 24) String stage,
            @Size(max = 120) String primaryHospital,
            @Size(max = 80) String primaryDepartment,
            @Size(max = 60) String primaryDoctor,
            LocalDate startDate,
            LocalDate nextFollowUpDate,
            @Size(max = 1000) String summary,
            @Size(max = 800) String attentionNotes
    ) {}

    public record UpdateCaseStageRequest(@NotBlank String stage) {}

    public record SaveMedicalRequest(
            Long caseId,
            @Size(max = 24) String visitStage,
            LocalDate visitDate,
            @Size(max = 24) String recordType,
            @Size(max = 120) String diseaseName,
            @NotBlank(message = "医院或机构名称不能为空") @Size(max = 120) String hospital,
            @Size(max = 80) String department,
            @Size(max = 60) String doctorName,
            Double costAmount,
            @Size(max = 500) String symptoms,
            @Size(max = 500) String diagnosis,
            @Size(max = 500) String keyIndicators,
            @Size(max = 800) String medications,
            LocalDate followUpDate,
            @Size(max = 2000) String attachmentUrls,
            @Size(max = 1500) String notes
    ) {}

    public record SaveMedicationRequest(
            Long medicalRecordId,
            @NotBlank(message = "药品名称不能为空") @Size(max = 120) String drugName,
            @Size(max = 80) String dosage,
            @Size(max = 60) String frequency,
            @Size(max = 300) String timingNote,
            @Size(max = 120) String remindTimes,
            LocalDate startDate,
            LocalDate endDate,
            Boolean active,
            @Size(max = 500) String notes,
            java.math.BigDecimal stockQuantity,
            @Size(max = 12) String stockUnit,
            java.math.BigDecimal dosePerIntake,
            Integer refillThresholdDays,
            LocalDate expiryDate
    ) {}

    public record StockAdjustRequest(
            String changeType,
            java.math.BigDecimal quantity,
            LocalDate date,
            @Size(max = 300) String note
    ) {}

    public record CreateWorkoutRequest(
            LocalDate workoutDate,
            @NotBlank(message = "运动项目不能为空") @Size(max = 30) String sportType,
            @Min(value = 1, message = "运动时长至少 1 分钟") int durationMinutes,
            @Size(max = 16) String intensity,
            Integer calories,
            Double weightKg,
            @Size(max = 300) String feeling
    ) {}

    @GetMapping("/profile")
    public ApiResponse<HealthProfile> getProfile() {
        return ApiResponse.ok(healthService.getOrCreateProfile());
    }

    @PutMapping("/profile")
    public ApiResponse<HealthProfile> updateProfile(@Valid @RequestBody UpdateProfileRequest req) {
        return ApiResponse.ok(healthService.updateProfile(
                req.bloodType(), req.heightCm(), req.weightKg(),
                req.allergies(), req.chronicConditions(), req.regularMedications(), req.emergencyContact()
        ));
    }

    // ==================== 长期病程 / 诊疗流水线 ====================

    @GetMapping("/cases")
    public ApiResponse<List<HealthService.MedicalCaseDetail>> listCases() {
        return ApiResponse.ok(healthService.listMedicalCases());
    }

    @PostMapping("/cases")
    public ApiResponse<MedicalCase> createCase(@Valid @RequestBody SaveCaseRequest req) {
        return ApiResponse.ok(healthService.createMedicalCase(
                req.title(), req.stage(), req.primaryHospital(), req.primaryDepartment(),
                req.primaryDoctor(), req.startDate(), req.nextFollowUpDate(),
                req.summary(), req.attentionNotes()
        ));
    }

    @PutMapping("/cases/{id}")
    public ApiResponse<MedicalCase> updateCase(@PathVariable Long id, @Valid @RequestBody SaveCaseRequest req) {
        return ApiResponse.ok(healthService.updateMedicalCase(
                id, req.title(), req.stage(), req.primaryHospital(), req.primaryDepartment(),
                req.primaryDoctor(), req.startDate(), req.nextFollowUpDate(),
                req.summary(), req.attentionNotes()
        ));
    }

    @PatchMapping("/cases/{id}/stage")
    public ApiResponse<MedicalCase> updateCaseStage(
            @PathVariable Long id,
            @Valid @RequestBody UpdateCaseStageRequest req
    ) {
        return ApiResponse.ok(healthService.updateMedicalCaseStage(id, req.stage()));
    }

    @DeleteMapping("/cases/{id}")
    public ApiResponse<Void> deleteCase(@PathVariable Long id) {
        healthService.deleteMedicalCase(id);
        return ApiResponse.ok();
    }

    // ==================== 单次就诊与体检 ====================

    @GetMapping("/medical")
    public ApiResponse<List<MedicalRecord>> listMedical() {
        return ApiResponse.ok(healthService.listMedicalRecords());
    }

    @PostMapping("/medical")
    public ApiResponse<MedicalRecord> createMedical(@Valid @RequestBody SaveMedicalRequest req) {
        return ApiResponse.ok(healthService.createMedicalRecord(
                req.caseId(), req.visitStage(), req.visitDate(), req.recordType(), req.diseaseName(),
                req.hospital(), req.department(), req.doctorName(), req.costAmount(),
                req.symptoms(), req.diagnosis(), req.keyIndicators(), req.medications(),
                req.followUpDate(), req.attachmentUrls(), req.notes()
        ));
    }

    @PutMapping("/medical/{id}")
    public ApiResponse<MedicalRecord> updateMedical(@PathVariable Long id, @Valid @RequestBody SaveMedicalRequest req) {
        return ApiResponse.ok(healthService.updateMedicalRecord(
                id, req.caseId(), req.visitStage(), req.visitDate(), req.recordType(), req.diseaseName(),
                req.hospital(), req.department(), req.doctorName(), req.costAmount(),
                req.symptoms(), req.diagnosis(), req.keyIndicators(), req.medications(),
                req.followUpDate(), req.attachmentUrls(), req.notes()
        ));
    }

    @DeleteMapping("/medical/{id}")
    public ApiResponse<Void> deleteMedical(@PathVariable Long id) {
        healthService.deleteMedicalRecord(id);
        return ApiResponse.ok();
    }

    // ==================== 结构化用药与服药打卡 ====================

    @GetMapping("/medications")
    public ApiResponse<List<HealthService.MedicationPlanView>> listMedications(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ApiResponse.ok(healthService.listMedicationPlans(date));
    }

    @PostMapping("/medications")
    public ApiResponse<MedicationPlan> createMedication(@Valid @RequestBody SaveMedicationRequest req) {
        return ApiResponse.ok(healthService.createMedicationPlan(
                req.medicalRecordId(), req.drugName(), req.dosage(), req.frequency(),
                req.timingNote(), req.remindTimes(), req.startDate(), req.endDate(),
                req.active(), req.notes(),
                req.stockQuantity(), req.stockUnit(), req.dosePerIntake(),
                req.refillThresholdDays(), req.expiryDate()
        ));
    }

    @PutMapping("/medications/{id}")
    public ApiResponse<MedicationPlan> updateMedication(
            @PathVariable Long id,
            @Valid @RequestBody SaveMedicationRequest req
    ) {
        return ApiResponse.ok(healthService.updateMedicationPlan(
                id, req.medicalRecordId(), req.drugName(), req.dosage(), req.frequency(),
                req.timingNote(), req.remindTimes(), req.startDate(), req.endDate(),
                req.active(), req.notes(),
                req.stockQuantity(), req.stockUnit(), req.dosePerIntake(),
                req.refillThresholdDays(), req.expiryDate()
        ));
    }

    @DeleteMapping("/medications/{id}")
    public ApiResponse<Void> deleteMedication(@PathVariable Long id) {
        healthService.deleteMedicationPlan(id);
        return ApiResponse.ok();
    }

    @PostMapping("/medications/{id}/toggle-dose")
    public ApiResponse<HealthService.DoseToggleResult> toggleDose(
            @PathVariable Long id,
            @RequestParam(defaultValue = "全天") String slot,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ApiResponse.ok(healthService.toggleMedicationDose(id, slot, date));
    }

    @PostMapping("/medications/{id}/stock")
    public ApiResponse<HealthService.MedicationPlanView> adjustStock(
            @PathVariable Long id,
            @Valid @RequestBody StockAdjustRequest req
    ) {
        return ApiResponse.ok(healthService.adjustMedicationStock(
                id, req.changeType(), req.quantity(), req.date(), req.note()));
    }

    @GetMapping("/medications/{id}/stock-logs")
    public ApiResponse<List<MedicationStockLog>> listStockLogs(@PathVariable Long id) {
        return ApiResponse.ok(healthService.listStockLogs(id));
    }

    // ==================== 运动与体征 ====================

    @GetMapping("/workouts")
    public ApiResponse<List<WorkoutLog>> listWorkouts() {
        return ApiResponse.ok(healthService.listWorkouts());
    }

    @PostMapping("/workouts")
    public ApiResponse<WorkoutLog> createWorkout(@Valid @RequestBody CreateWorkoutRequest req) {
        return ApiResponse.ok(healthService.createWorkout(
                req.workoutDate(), req.sportType(), req.durationMinutes(),
                req.intensity(), req.calories(), req.weightKg(), req.feeling()
        ));
    }

    @DeleteMapping("/workouts/{id}")
    public ApiResponse<Void> deleteWorkout(@PathVariable Long id) {
        healthService.deleteWorkout(id);
        return ApiResponse.ok();
    }
}
