package com.anchoros.life;

import com.anchoros.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/life/habits")
public class LifeController {

    private final LifeService lifeService;

    public LifeController(LifeService lifeService) {
        this.lifeService = lifeService;
    }

    public record CreateHabitRequest(
            @NotBlank(message = "习惯名称不能为空")
            @Size(max = 60, message = "习惯名称不能超过 60 字")
            String name,
            @Size(max = 24)
            String tag,
            Boolean checkToday
    ) {}

    public record ToggleResult(Long habitId, LocalDate date, boolean checked) {}

    @GetMapping
    public ApiResponse<LifeService.HabitMatrix> getMatrix(@RequestParam(defaultValue = "7") int days) {
        return ApiResponse.ok(lifeService.getRecentMatrix(days));
    }

    @PostMapping
    public ApiResponse<Habit> create(@Valid @RequestBody CreateHabitRequest request) {
        return ApiResponse.ok(lifeService.createHabit(
                request.name(),
                request.tag(),
                Boolean.TRUE.equals(request.checkToday())
        ));
    }

    @PostMapping("/{id}/toggle")
    public ApiResponse<ToggleResult> toggle(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        LocalDate target = date != null ? date : LocalDate.now();
        boolean checked = lifeService.toggleCheckin(id, target);
        return ApiResponse.ok(new ToggleResult(id, target, checked));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        lifeService.deleteHabit(id);
        return ApiResponse.ok();
    }
}
