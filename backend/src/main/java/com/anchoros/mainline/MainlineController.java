package com.anchoros.mainline;

import com.anchoros.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/mainline")
public class MainlineController {

    private final MainlineService mainlineService;
    private final FocusSessionService focusSessionService;

    public MainlineController(MainlineService mainlineService, FocusSessionService focusSessionService) {
        this.mainlineService = mainlineService;
        this.focusSessionService = focusSessionService;
    }

    public record UpdateGoalRequest(
            @NotBlank(message = "主线标题不能为空")
            @Size(max = 120, message = "主线标题不能超过 120 字")
            String title,
            @Size(max = 500, message = "主线说明不能超过 500 字")
            String description,
            LocalDate startDate,
            LocalDate targetDate
    ) {}

    public record CreateTaskRequest(
            @NotBlank(message = "任务内容不能为空")
            @Size(max = 200, message = "任务内容不能超过 200 字")
            String title,
            @Size(max = 500, message = "备注不能超过 500 字")
            String notes,
            LocalDate focusDate,
            @Size(max = 60)
            String originLabel,
            Integer estimatedPomodoros
    ) {}

    public record UpdateTaskRequest(
            @NotBlank(message = "任务内容不能为空")
            @Size(max = 200, message = "任务内容不能超过 200 字")
            String title,
            @Size(max = 500, message = "备注不能超过 500 字")
            String notes
    ) {}

    public record CreateStepRequest(
            @NotBlank(message = "步骤内容不能为空")
            @Size(max = 220, message = "步骤内容不能超过 220 字")
            String text
    ) {}

    @GetMapping("/goal")
    public ApiResponse<MainlineGoal> getGoal() {
        return ApiResponse.ok(mainlineService.getOrCreateActiveGoal());
    }

    @PutMapping("/goal")
    public ApiResponse<MainlineGoal> updateGoal(@Valid @RequestBody UpdateGoalRequest request) {
        return ApiResponse.ok(mainlineService.updateActiveGoal(
                request.title(), request.description(), request.startDate(), request.targetDate()
        ));
    }

    @GetMapping("/tasks")
    public ApiResponse<List<FocusTask>> listTasks(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ApiResponse.ok(mainlineService.listTasksByDate(date));
    }

    @PostMapping("/tasks")
    public ApiResponse<FocusTask> createTask(@Valid @RequestBody CreateTaskRequest request) {
        return ApiResponse.ok(mainlineService.createTask(
                request.title(),
                request.notes(),
                request.focusDate(),
                null,
                request.originLabel(),
                request.estimatedPomodoros()
        ));
    }

    @PutMapping("/tasks/{id}")
    public ApiResponse<FocusTask> updateTask(@PathVariable Long id, @Valid @RequestBody UpdateTaskRequest request) {
        return ApiResponse.ok(mainlineService.updateTask(id, request.title(), request.notes()));
    }

    @PatchMapping("/tasks/{id}/toggle")
    public ApiResponse<FocusTask> toggleTask(@PathVariable Long id) {
        return ApiResponse.ok(mainlineService.toggleTask(id));
    }

    @PatchMapping("/tasks/{id}/pomodoro")
    public ApiResponse<FocusTask> completePomodoro(@PathVariable Long id) {
        return ApiResponse.ok(mainlineService.incrementPomodoro(id));
    }

    @DeleteMapping("/tasks/{id}")
    public ApiResponse<Void> deleteTask(@PathVariable Long id) {
        mainlineService.deleteTask(id);
        return ApiResponse.ok();
    }

    // ==================== 里程碑接口 ====================

    @GetMapping("/milestones")
    public ApiResponse<List<MainlineService.MilestoneView>> listMilestones() {
        return ApiResponse.ok(mainlineService.listMilestones());
    }

    @PostMapping("/milestones/{milestoneId}/steps")
    public ApiResponse<MilestoneStep> addStep(
            @PathVariable Long milestoneId,
            @Valid @RequestBody CreateStepRequest request
    ) {
        return ApiResponse.ok(mainlineService.addStep(milestoneId, request.text()));
    }

    @PatchMapping("/milestones/steps/{stepId}/toggle")
    public ApiResponse<MilestoneStep> toggleStep(@PathVariable Long stepId) {
        return ApiResponse.ok(mainlineService.toggleStep(stepId));
    }

    @PostMapping("/milestones/steps/{stepId}/push-today")
    public ApiResponse<FocusTask> pushStepToToday(@PathVariable Long stepId) {
        return ApiResponse.ok(mainlineService.pushStepToToday(stepId));
    }

    // ==================== 番茄专注记录与时间统计 ====================

    @GetMapping("/focus-sessions")
    public ApiResponse<FocusSessionService.FocusStatsResponse> listFocusSessions(
            @RequestParam(defaultValue = "week") String range
    ) {
        return ApiResponse.ok(focusSessionService.getStats(range));
    }

    @PostMapping("/focus-sessions")
    public ApiResponse<FocusSession> createFocusSession(
            @RequestBody FocusSessionService.CreateSessionRequest request
    ) {
        return ApiResponse.ok(focusSessionService.createSession(request));
    }

    @DeleteMapping("/focus-sessions/{id}")
    public ApiResponse<Void> deleteFocusSession(@PathVariable Long id) {
        focusSessionService.deleteSession(id);
        return ApiResponse.ok();
    }
}
