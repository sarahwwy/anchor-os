package com.anchoros.health;

import com.anchoros.common.ApiResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/health/indicators")
public class HealthIndicatorController {

    private final HealthIndicatorService service;

    public HealthIndicatorController(HealthIndicatorService service) {
        this.service = service;
    }

    @GetMapping("/definitions")
    public ApiResponse<List<IndicatorDefinition>> definitions() {
        return ApiResponse.ok(service.listDefinitions());
    }

    @PostMapping("/definitions")
    public ApiResponse<IndicatorDefinition> createDefinition(
            @RequestBody HealthIndicatorService.CustomDefinitionRequest req
    ) {
        return ApiResponse.ok(service.createCustomDefinition(req));
    }

    @PatchMapping("/definitions/{id}/active")
    public ApiResponse<IndicatorDefinition> toggleDefinition(
            @PathVariable Long id,
            @RequestBody Map<String, Boolean> body
    ) {
        boolean active = body != null && Boolean.TRUE.equals(body.get("active"));
        return ApiResponse.ok(service.toggleDefinitionActive(id, active));
    }

    @GetMapping
    public ApiResponse<List<Map<String, Object>>> list(
            @RequestParam(required = false) String code,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) Long caseId,
            @RequestParam(required = false) Long recordId
    ) {
        return ApiResponse.ok(service.listIndicators(code, category, from, to, caseId, recordId));
    }

    @PostMapping("/batch")
    public ApiResponse<List<Map<String, Object>>> batchSave(
            @RequestBody HealthIndicatorService.BatchSaveRequest req
    ) {
        return ApiResponse.ok(service.batchSave(req));
    }

    @PutMapping("/{id}")
    public ApiResponse<Map<String, Object>> update(
            @PathVariable Long id,
            @RequestBody HealthIndicatorService.UpdateIndicatorRequest req
    ) {
        return ApiResponse.ok(service.updateIndicator(id, req));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        service.deleteIndicator(id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/trend")
    public ApiResponse<List<Map<String, Object>>> trend(
            @RequestParam String codes,
            @RequestParam(defaultValue = "1y") String range
    ) {
        List<String> codeList = Arrays.stream(codes.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        return ApiResponse.ok(service.trend(codeList, range));
    }

    @GetMapping("/compare")
    public ApiResponse<Map<String, Object>> compare(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateA,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateB
    ) {
        return ApiResponse.ok(service.compare(dateA, dateB));
    }

    @PostMapping("/parse-text")
    public ApiResponse<List<Map<String, Object>>> parseText(@RequestBody Map<String, String> body) {
        String text = body != null ? body.get("text") : null;
        return ApiResponse.ok(service.parseText(text));
    }

    @GetMapping("/export")
    public ResponseEntity<byte[]> exportCsv(
            @RequestParam(required = false) String codes,
            @RequestParam(defaultValue = "all") String range
    ) {
        List<String> codeList = (codes == null || codes.isBlank()) ? List.of()
                : Arrays.stream(codes.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
        byte[] csv = service.exportCsv(codeList, range);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"anchoros-indicators.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }
}
