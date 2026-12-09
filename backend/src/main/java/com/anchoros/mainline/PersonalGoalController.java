package com.anchoros.mainline;

import com.anchoros.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/goals")
public class PersonalGoalController {

    private final PersonalGoalService service;

    public PersonalGoalController(PersonalGoalService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<List<PersonalGoalService.GoalView>> list(
            @RequestParam(defaultValue = "ALL") String status
    ) {
        return ApiResponse.ok(service.listGoals(status));
    }

    @PostMapping
    public ApiResponse<PersonalGoal> create(@RequestBody PersonalGoalService.GoalRequest req) {
        return ApiResponse.ok(service.createGoal(req));
    }

    @PutMapping("/{id}")
    public ApiResponse<PersonalGoal> update(
            @PathVariable Long id,
            @RequestBody PersonalGoalService.GoalRequest req
    ) {
        return ApiResponse.ok(service.updateGoal(id, req));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        service.deleteGoal(id);
        return ApiResponse.ok();
    }

    @PostMapping("/{goalId}/tasks")
    public ApiResponse<PersonalGoalTask> addTask(
            @PathVariable Long goalId,
            @RequestBody PersonalGoalService.TaskRequest req
    ) {
        return ApiResponse.ok(service.addTask(goalId, req));
    }

    @PatchMapping("/tasks/{taskId}/status")
    public ApiResponse<PersonalGoalTask> updateTaskStatus(
            @PathVariable Long taskId,
            @RequestBody Map<String, String> body
    ) {
        return ApiResponse.ok(service.updateTaskStatus(taskId, body != null ? body.get("status") : "TODO"));
    }

    @DeleteMapping("/tasks/{taskId}")
    public ApiResponse<Void> deleteTask(@PathVariable Long taskId) {
        service.deleteTask(taskId);
        return ApiResponse.ok();
    }
}
