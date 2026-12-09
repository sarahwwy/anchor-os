package com.anchoros.ledger;

import com.anchoros.common.ApiResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ledger")
public class LedgerController {

    private final LedgerService ledgerService;

    public LedgerController(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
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
}
