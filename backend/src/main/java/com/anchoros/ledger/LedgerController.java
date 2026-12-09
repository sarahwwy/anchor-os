package com.anchoros.ledger;

import com.anchoros.common.ApiResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ledger")
public class LedgerController {

    private final LedgerService ledgerService;
    private final LedgerBudgetAndReportService budgetAndReportService;
    private final WechatBillImportService wechatImportService;
    private final LedgerLinkService linkService;

    public LedgerController(
            LedgerService ledgerService,
            LedgerBudgetAndReportService budgetAndReportService,
            WechatBillImportService wechatImportService,
            LedgerLinkService linkService
    ) {
        this.ledgerService = ledgerService;
        this.budgetAndReportService = budgetAndReportService;
        this.wechatImportService = wechatImportService;
        this.linkService = linkService;
    }

    @GetMapping("/accounts")
    public ApiResponse<Map<String, Object>> listAccounts() {
        return ApiResponse.ok(ledgerService.listAccounts());
    }

    @PostMapping("/accounts")
    public ApiResponse<LedgerAccount> createAccount(@RequestBody LedgerService.AccountRequest req) {
        return ApiResponse.ok(ledgerService.createAccount(req));
    }

    @PutMapping("/accounts/{id}")
    public ApiResponse<LedgerAccount> updateAccount(
            @PathVariable Long id,
            @RequestBody LedgerService.AccountRequest req
    ) {
        return ApiResponse.ok(ledgerService.updateAccount(id, req));
    }

    @PatchMapping("/accounts/{id}/active")
    public ApiResponse<LedgerAccount> toggleAccountActive(
            @PathVariable Long id,
            @RequestBody Map<String, Boolean> body
    ) {
        boolean active = body != null && Boolean.TRUE.equals(body.get("active"));
        return ApiResponse.ok(ledgerService.toggleAccountActive(id, active));
    }

    @DeleteMapping("/accounts/{id}")
    public ApiResponse<Void> deleteAccount(@PathVariable Long id) {
        ledgerService.deleteAccount(id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/categories")
    public ApiResponse<List<LedgerCategory>> listCategories(
            @RequestParam(required = false) String direction
    ) {
        return ApiResponse.ok(ledgerService.listCategories(direction));
    }

    @PostMapping("/categories")
    public ApiResponse<LedgerCategory> createCategory(@RequestBody LedgerService.CategoryRequest req) {
        return ApiResponse.ok(ledgerService.createCategory(req));
    }

    @PutMapping("/categories/{id}")
    public ApiResponse<LedgerCategory> updateCategory(
            @PathVariable Long id,
            @RequestBody LedgerService.CategoryRequest req
    ) {
        return ApiResponse.ok(ledgerService.updateCategory(id, req));
    }

    @DeleteMapping("/categories/{id}")
    public ApiResponse<Void> deleteCategory(@PathVariable Long id) {
        ledgerService.deleteCategory(id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/entries")
    public ApiResponse<Map<String, Object>> listEntries(
            @RequestParam(required = false) String month,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String entryType,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long accountId,
            @RequestParam(required = false) BigDecimal minAmount,
            @RequestParam(required = false) BigDecimal maxAmount,
            @RequestParam(required = false) String keyword,
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "50") int size
    ) {
        return ApiResponse.ok(ledgerService.listEntries(
                month, from, to, entryType, categoryId, accountId, minAmount, maxAmount, keyword, page, size));
    }

    @PostMapping("/entries")
    public ApiResponse<Map<String, Object>> createEntry(@RequestBody LedgerService.EntryRequest req) {
        return ApiResponse.ok(ledgerService.createEntry(req));
    }

    @PutMapping("/entries/{id}")
    public ApiResponse<Map<String, Object>> updateEntry(
            @PathVariable Long id,
            @RequestBody LedgerService.EntryRequest req
    ) {
        return ApiResponse.ok(ledgerService.updateEntry(id, req));
    }

    @DeleteMapping("/entries/{id}")
    public ApiResponse<Void> deleteEntry(@PathVariable Long id) {
        ledgerService.deleteEntry(id);
        return ApiResponse.ok(null);
    }

    @GetMapping("/recent")
    public ApiResponse<Map<String, Object>> recentUsed() {
        return ApiResponse.ok(ledgerService.recentUsed());
    }

    // ==================== 预算与报表 ====================

    @GetMapping("/budgets")
    public ApiResponse<Map<String, Object>> getBudgets(@RequestParam(required = false) String month) {
        return ApiResponse.ok(budgetAndReportService.getBudgets(month));
    }

    @PutMapping("/budgets")
    public ApiResponse<Map<String, Object>> saveBudgets(
            @RequestBody LedgerBudgetAndReportService.SaveBudgetsRequest req
    ) {
        return ApiResponse.ok(budgetAndReportService.saveBudgets(req));
    }

    @PostMapping("/budgets/copy")
    public ApiResponse<Map<String, Object>> copyBudgets(
            @RequestParam String from,
            @RequestParam String to
    ) {
        return ApiResponse.ok(budgetAndReportService.copyBudgets(from, to));
    }

    @GetMapping("/reports/monthly")
    public ApiResponse<Map<String, Object>> monthlyReport(@RequestParam(required = false) String month) {
        return ApiResponse.ok(budgetAndReportService.monthlyReport(month));
    }

    @GetMapping("/reports/trend")
    public ApiResponse<List<Map<String, Object>>> trendReport(@RequestParam(defaultValue = "12") int months) {
        return ApiResponse.ok(budgetAndReportService.trendReport(months));
    }

    @GetMapping("/reports/export")
    public ResponseEntity<byte[]> exportCsv(@RequestParam(required = false) Integer year) {
        int y = year != null ? year : LocalDate.now().getYear();
        byte[] csv = budgetAndReportService.exportAnnualCsv(y);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"anchoros-ledger-" + y + ".csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }

    // ==================== 微信账单导入 ====================

    @PostMapping("/import/wechat/preview")
    public ApiResponse<Map<String, Object>> previewWechat(@RequestParam("file") MultipartFile file) {
        return ApiResponse.ok(wechatImportService.preview(file));
    }

    @PostMapping("/import/wechat/commit")
    public ApiResponse<Map<String, Object>> commitWechat(
            @RequestBody WechatBillImportService.CommitRequest req
    ) {
        return ApiResponse.ok(wechatImportService.commit(req));
    }

    @DeleteMapping("/import/batches/{batchNo}")
    public ApiResponse<Map<String, Object>> rollbackBatch(@PathVariable String batchNo) {
        int deleted = wechatImportService.rollbackBatch(batchNo);
        return ApiResponse.ok(Map.of("batchNo", batchNo, "deletedCount", deleted));
    }

    @GetMapping("/import/rules")
    public ApiResponse<List<LedgerImportRule>> listImportRules() {
        return ApiResponse.ok(wechatImportService.listRules());
    }

    @PostMapping("/import/rules")
    public ApiResponse<LedgerImportRule> createImportRule(@RequestBody Map<String, Object> body) {
        String keyword = body.get("keyword") != null ? String.valueOf(body.get("keyword")) : null;
        Long categoryId = body.get("categoryId") != null ? ((Number) body.get("categoryId")).longValue() : null;
        return ApiResponse.ok(wechatImportService.createRule(keyword, categoryId));
    }

    @DeleteMapping("/import/rules/{id}")
    public ApiResponse<Void> deleteImportRule(@PathVariable Long id) {
        wechatImportService.deleteRule(id);
        return ApiResponse.ok(null);
    }

    // ==================== 跨模块联动 ====================

    @PostMapping("/entries/from-medical/{recordId}")
    public ApiResponse<Map<String, Object>> syncFromMedical(
            @PathVariable Long recordId,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        Long accountId = body != null && body.get("accountId") != null
                ? ((Number) body.get("accountId")).longValue() : null;
        boolean updateIfExists = body != null && Boolean.TRUE.equals(body.get("updateIfExists"));
        return ApiResponse.ok(linkService.syncFromMedical(recordId, accountId, updateIfExists));
    }

    @PostMapping("/entries/from-subscription/{subId}")
    public ApiResponse<Map<String, Object>> confirmSubscription(
            @PathVariable Long subId,
            @RequestBody(required = false) Map<String, Object> body
    ) {
        Long accountId = body != null && body.get("accountId") != null
                ? ((Number) body.get("accountId")).longValue() : null;
        return ApiResponse.ok(linkService.confirmSubscription(subId, accountId));
    }

    @GetMapping("/reports/runway-expense")
    public ApiResponse<Map<String, Object>> runwayExpense() {
        return ApiResponse.ok(linkService.getRunwayExpense());
    }
}
