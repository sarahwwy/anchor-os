package com.anchoros.admin;

import com.anchoros.butler.ButlerAlert;
import com.anchoros.butler.ButlerRuleConfig;
import com.anchoros.butler.ButlerRuleLog;
import com.anchoros.butler.ButlerService;
import com.anchoros.common.ApiResponse;
import com.anchoros.health.HealthStandard;
import com.anchoros.ledger.LedgerCategory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Web 管理端统一控制器（/api/admin/**，由 JwtAuthFilter 强制校验 ADMIN 角色）。
 */
@RestController
@RequestMapping("/api/admin")
public class AdminConsoleController {

    private final AdminConsoleService service;

    public AdminConsoleController(AdminConsoleService service) {
        this.service = service;
    }

    public record BatchIdsRequest(List<Long> ids) {}

    // ---------- 1. 系统公告 ----------
    @GetMapping("/announcements")
    public ApiResponse<List<SystemAnnouncement>> listAnnouncements(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status
    ) {
        return ApiResponse.ok(service.listAnnouncementsAdmin(keyword, status));
    }

    @PostMapping("/announcements")
    public ApiResponse<SystemAnnouncement> createAnnouncement(@RequestBody AdminConsoleService.AnnouncementRequest req) {
        return ApiResponse.ok(service.createAnnouncement(req));
    }

    @PutMapping("/announcements/{id}")
    public ApiResponse<SystemAnnouncement> updateAnnouncement(
            @PathVariable Long id,
            @RequestBody AdminConsoleService.AnnouncementRequest req
    ) {
        return ApiResponse.ok(service.updateAnnouncement(id, req));
    }

    @DeleteMapping("/announcements/{id}")
    public ApiResponse<Void> deleteAnnouncement(@PathVariable Long id) {
        service.deleteAnnouncement(id);
        return ApiResponse.ok(null);
    }

    // ---------- 2. 意见反馈 ----------
    @GetMapping("/feedbacks")
    public ApiResponse<List<UserFeedback>> listFeedbacks(
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String status
    ) {
        return ApiResponse.ok(service.listFeedbacksAdmin(username, status));
    }

    @PostMapping("/feedbacks/{id}/reply")
    public ApiResponse<UserFeedback> replyFeedback(
            @PathVariable Long id,
            @RequestBody AdminConsoleService.FeedbackReplyRequest req
    ) {
        return ApiResponse.ok(service.replyFeedback(id, req));
    }

    @DeleteMapping("/feedbacks/{id}")
    public ApiResponse<Void> deleteFeedback(@PathVariable Long id) {
        service.deleteFeedbacks(List.of(id));
        return ApiResponse.ok(null);
    }

    @PostMapping("/feedbacks/batch-delete")
    public ApiResponse<Void> batchDeleteFeedbacks(@RequestBody BatchIdsRequest req) {
        service.deleteFeedbacks(req != null ? req.ids() : List.of());
        return ApiResponse.ok(null);
    }

    // ---------- 3. 操作日志 ----------
    @GetMapping("/operation-logs")
    public ApiResponse<List<OperationLog>> listOperationLogs(
            @RequestParam(required = false) String module,
            @RequestParam(required = false) String username,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "100") int limit
    ) {
        return ApiResponse.ok(service.listOperationLogs(module, username, keyword, limit));
    }

    // ---------- 4. 健康记录与健康标准 ----------
    @GetMapping("/health-records")
    public ApiResponse<List<AdminConsoleService.AdminHealthRecordView>> listHealthRecords(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) Long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate
    ) {
        return ApiResponse.ok(service.listAllHealthRecords(keyword, userId, startDate, endDate));
    }

    @DeleteMapping("/health-records/{id}")
    public ApiResponse<Void> deleteHealthRecord(@PathVariable Long id) {
        service.deleteHealthRecords(List.of(id));
        return ApiResponse.ok(null);
    }

    @PostMapping("/health-records/batch-delete")
    public ApiResponse<Void> batchDeleteHealthRecords(@RequestBody BatchIdsRequest req) {
        service.deleteHealthRecords(req != null ? req.ids() : List.of());
        return ApiResponse.ok(null);
    }

    @GetMapping("/health-standards")
    public ApiResponse<List<HealthStandard>> listHealthStandards() {
        return ApiResponse.ok(service.listGlobalHealthStandards());
    }

    @PutMapping("/health-standards/{key}")
    public ApiResponse<HealthStandard> updateHealthStandard(
            @PathVariable String key,
            @RequestBody AdminConsoleService.StandardUpdateRequest req
    ) {
        return ApiResponse.ok(service.updateGlobalHealthStandard(key, req));
    }

    // ---------- 5. 收支分类 ----------
    @GetMapping("/ledger-categories")
    public ApiResponse<List<LedgerCategory>> listLedgerCategories(
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String direction
    ) {
        return ApiResponse.ok(service.listLedgerCategoriesAdmin(keyword, direction));
    }

    @PostMapping("/ledger-categories")
    public ApiResponse<LedgerCategory> createLedgerCategory(@RequestBody AdminConsoleService.CategoryRequest req) {
        return ApiResponse.ok(service.createLedgerCategoryAdmin(req));
    }

    @PutMapping("/ledger-categories/{id}")
    public ApiResponse<LedgerCategory> updateLedgerCategory(
            @PathVariable Long id,
            @RequestBody AdminConsoleService.CategoryRequest req
    ) {
        return ApiResponse.ok(service.updateLedgerCategoryAdmin(id, req));
    }

    @PostMapping("/ledger-categories/batch-delete")
    public ApiResponse<Void> batchDeleteLedgerCategories(@RequestBody BatchIdsRequest req) {
        service.deleteLedgerCategoriesAdmin(req != null ? req.ids() : List.of());
        return ApiResponse.ok(null);
    }

    // ---------- 6. 习惯模板 ----------
    @GetMapping("/habit-templates")
    public ApiResponse<List<HabitTemplate>> listHabitTemplates(@RequestParam(required = false) String keyword) {
        return ApiResponse.ok(service.listHabitTemplatesAdmin(keyword));
    }

    @PostMapping("/habit-templates")
    public ApiResponse<HabitTemplate> createHabitTemplate(@RequestBody AdminConsoleService.HabitTemplateRequest req) {
        return ApiResponse.ok(service.createHabitTemplate(req));
    }

    @PutMapping("/habit-templates/{id}")
    public ApiResponse<HabitTemplate> updateHabitTemplate(
            @PathVariable Long id,
            @RequestBody AdminConsoleService.HabitTemplateRequest req
    ) {
        return ApiResponse.ok(service.updateHabitTemplate(id, req));
    }

    @DeleteMapping("/habit-templates/{id}")
    public ApiResponse<Void> deleteHabitTemplate(@PathVariable Long id) {
        service.deleteHabitTemplate(id);
        return ApiResponse.ok(null);
    }

    // ---------- 7. 数据分析看板 ----------
    @GetMapping("/analytics/users")
    public ApiResponse<AdminConsoleService.UserActivityAnalytics> getUserAnalytics(
            @RequestParam(defaultValue = "14") int days
    ) {
        return ApiResponse.ok(service.getUserActivityAnalytics(days));
    }

    @GetMapping("/analytics/modules")
    public ApiResponse<AdminConsoleService.ModuleUsageAnalytics> getModuleAnalytics(
            @RequestParam(defaultValue = "30d") String range
    ) {
        return ApiResponse.ok(service.getModuleUsageAnalytics(range));
    }

    @GetMapping("/analytics/health")
    public ApiResponse<AdminConsoleService.HealthAnalytics> getHealthAnalytics(
            @RequestParam(defaultValue = "14") int days
    ) {
        return ApiResponse.ok(service.getHealthAnalytics(days));
    }

    // ---------- 8. 智能联动规则与执行日志 ----------
    @GetMapping("/rules")
    public ApiResponse<List<ButlerRuleConfig>> listRules() {
        return ApiResponse.ok(service.listRulesAdmin());
    }

    @PutMapping("/rules/{ruleKey}")
    public ApiResponse<ButlerRuleConfig> updateRule(
            @PathVariable String ruleKey,
            @RequestBody ButlerService.UpdateRuleConfigRequest req
    ) {
        return ApiResponse.ok(service.updateRuleAdmin(ruleKey, req));
    }

    @PostMapping("/rules/patrol")
    public ApiResponse<List<ButlerAlert>> runPatrol() {
        return ApiResponse.ok(service.runPatrolAdmin());
    }

    @GetMapping("/rule-logs")
    public ApiResponse<List<ButlerRuleLog>> listRuleLogs() {
        return ApiResponse.ok(service.listRuleLogsAdmin());
    }
}
