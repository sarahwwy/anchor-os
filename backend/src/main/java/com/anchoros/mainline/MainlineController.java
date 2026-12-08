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

    public MainlineController(MainlineService mainlineService) {
        this.mainlineService = mainlineService;
    }

    public record UpdateGoalRequest(
            @NotBlank(message = "主线标题不能为空")
            @Size(max = 120, message = "主线标题不能超过 120 字")
            String title,
            @Size(max = 500, message = "主线说明不能超过 500 字")
            String description,
            LocalDate startDate
    ) {}

    public record CreateTaskRequest(
            @NotBlank(message = "任务内容不能为空")
            @Size(max = 200, message = "任务内容不能超过 200 字")
            String title,
            @Size(max = 500, message = "备注不能超过 500 字")
            String notes,
            LocalDate focusDate
    ) {}

    public record UpdateTaskRequest(
            @NotBlank(message = "任务内容不能为空")
            @Size(max = 200, message = "任务内容不能超过 200 字")
            String title,
            @Size(max = 500, message = "备注不能超过 500 字")
            String notes
    ) {}

    @GetMapping("/goal")
    public ApiResponse<MainlineGoal> getGoal() {
        return ApiResponse.ok(mainlineService.getOrCreateActiveGoal());
    }

    @PutMapping("/goal")
    public ApiResponse<MainlineGoal> updateGoal(@Valid @RequestBody UpdateGoalRequest request) {
        return ApiResponse.ok(mainlineService.updateActiveGoal(
                request.title(), request.description(), request.startDate()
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
                request.title(), request.notes(), request.focusDate(), null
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

    @DeleteMapping("/tasks/{id}")
    public ApiResponse<Void> deleteTask(@PathVariable Long id) {
        mainlineService.deleteTask(id);
        return ApiResponse.ok();
    }
}
