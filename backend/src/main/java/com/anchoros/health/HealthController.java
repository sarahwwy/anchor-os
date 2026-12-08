package com.anchoros.health;

import com.anchoros.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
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

    public record SaveMedicalRequest(
            LocalDate visitDate,
            @Size(max = 24) String recordType,
            @NotBlank(message = "医院或机构名称不能为空") @Size(max = 120) String hospital,
            @Size(max = 80) String department,
            @Size(max = 500) String symptoms,
            @Size(max = 500) String diagnosis,
            @Size(max = 800) String medications,
            LocalDate followUpDate,
            @Size(max = 2000) String attachmentUrls,
            @Size(max = 1500) String notes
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

    @GetMapping("/medical")
    public ApiResponse<List<MedicalRecord>> listMedical() {
        return ApiResponse.ok(healthService.listMedicalRecords());
    }

    @PostMapping("/medical")
    public ApiResponse<MedicalRecord> createMedical(@Valid @RequestBody SaveMedicalRequest req) {
        return ApiResponse.ok(healthService.createMedicalRecord(
                req.visitDate(), req.recordType(), req.hospital(), req.department(),
                req.symptoms(), req.diagnosis(), req.medications(),
                req.followUpDate(), req.attachmentUrls(), req.notes()
        ));
    }

    @PutMapping("/medical/{id}")
    public ApiResponse<MedicalRecord> updateMedical(@PathVariable Long id, @Valid @RequestBody SaveMedicalRequest req) {
        return ApiResponse.ok(healthService.updateMedicalRecord(
                id, req.visitDate(), req.recordType(), req.hospital(), req.department(),
                req.symptoms(), req.diagnosis(), req.medications(),
                req.followUpDate(), req.attachmentUrls(), req.notes()
        ));
    }

    @DeleteMapping("/medical/{id}")
    public ApiResponse<Void> deleteMedical(@PathVariable Long id) {
        healthService.deleteMedicalRecord(id);
        return ApiResponse.ok();
    }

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
