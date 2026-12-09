package com.anchoros.health;

import com.anchoros.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/health/daily")
public class DailyHealthController {

    private final DailyHealthService service;

    public DailyHealthController(DailyHealthService service) {
        this.service = service;
    }

    @GetMapping
    public ApiResponse<DailyHealthService.DailyHealthOverview> getOverview(
            @RequestParam(defaultValue = "7") int days
    ) {
        return ApiResponse.ok(service.getOverview(days));
    }

    @PutMapping
    public ApiResponse<DailyHealthLog> upsert(
            @RequestBody DailyHealthService.UpsertDailyHealthRequest request
    ) {
        return ApiResponse.ok(service.upsertDailyLog(request));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        service.deleteLog(id);
        return ApiResponse.ok();
    }

    @GetMapping("/standards")
    public ApiResponse<List<HealthStandard>> listStandards() {
        return ApiResponse.ok(service.listStandards());
    }

    @PutMapping("/standards/{key}")
    public ApiResponse<HealthStandard> updateStandard(
            @PathVariable String key,
            @RequestBody DailyHealthService.UpdateStandardRequest request
    ) {
        return ApiResponse.ok(service.updateStandard(key, request));
    }
}
