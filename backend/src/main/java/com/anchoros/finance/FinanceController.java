package com.anchoros.finance;

import com.anchoros.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/finance")
public class FinanceController {

    private final FinanceService financeService;

    public FinanceController(FinanceService financeService) {
        this.financeService = financeService;
    }

    public record SaveSnapshotRequest(
            @Size(max = 7) String snapshotMonth,
            double cashAmount,
            double investmentAmount,
            double debtAmount,
            double monthlyExpense,
            @Size(max = 500) String notes
    ) {}

    public record SaveSubscriptionRequest(
            @NotBlank(message = "订阅名称不能为空") @Size(max = 80) String name,
            @Size(max = 30) String category,
            double amount,
            @Size(max = 16) String billingCycle,
            LocalDate nextBillingDate,
            Boolean active,
            @Size(max = 300) String notes
    ) {}

    @GetMapping("/snapshots")
    public ApiResponse<List<AssetSnapshot>> listSnapshots() {
        return ApiResponse.ok(financeService.listSnapshots());
    }

    @PostMapping("/snapshots")
    public ApiResponse<AssetSnapshot> saveSnapshot(@Valid @RequestBody SaveSnapshotRequest req) {
        return ApiResponse.ok(financeService.saveSnapshot(
                req.snapshotMonth(), req.cashAmount(), req.investmentAmount(),
                req.debtAmount(), req.monthlyExpense(), req.notes()
        ));
    }

    @DeleteMapping("/snapshots/{id}")
    public ApiResponse<Void> deleteSnapshot(@PathVariable Long id) {
        financeService.deleteSnapshot(id);
        return ApiResponse.ok();
    }

    @GetMapping("/subscriptions")
    public ApiResponse<List<RecurringSubscription>> listSubscriptions() {
        return ApiResponse.ok(financeService.listSubscriptions());
    }

    @PostMapping("/subscriptions")
    public ApiResponse<RecurringSubscription> createSubscription(@Valid @RequestBody SaveSubscriptionRequest req) {
        return ApiResponse.ok(financeService.createSubscription(
                req.name(), req.category(), req.amount(), req.billingCycle(),
                req.nextBillingDate(), req.active(), req.notes()
        ));
    }

    @PutMapping("/subscriptions/{id}")
    public ApiResponse<RecurringSubscription> updateSubscription(
            @PathVariable Long id,
            @Valid @RequestBody SaveSubscriptionRequest req
    ) {
        return ApiResponse.ok(financeService.updateSubscription(
                id, req.name(), req.category(), req.amount(), req.billingCycle(),
                req.nextBillingDate(), req.active(), req.notes()
        ));
    }

    @DeleteMapping("/subscriptions/{id}")
    public ApiResponse<Void> deleteSubscription(@PathVariable Long id) {
        financeService.deleteSubscription(id);
        return ApiResponse.ok();
    }
}
