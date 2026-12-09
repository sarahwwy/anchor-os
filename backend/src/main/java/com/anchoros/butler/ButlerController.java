package com.anchoros.butler;

import com.anchoros.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 个人管家接口：晨间/实时简报、规则巡检预警、忽略预警、晚间复盘初稿。
 */
@RestController
@RequestMapping("/api/butler")
public class ButlerController {

    private final ButlerService butlerService;

    public ButlerController(ButlerService butlerService) {
        this.butlerService = butlerService;
    }

    @GetMapping("/briefing")
    public ApiResponse<ButlerService.DailyBriefing> getBriefing() {
        return ApiResponse.ok(butlerService.getDailyBriefing());
    }

    @PostMapping("/patrol")
    public ApiResponse<List<ButlerAlert>> runPatrol() {
        return ApiResponse.ok(butlerService.runRulePatrol());
    }

    @PostMapping("/alerts/{id}/dismiss")
    public ApiResponse<Void> dismissAlert(@PathVariable Long id) {
        butlerService.dismissAlert(id);
        return ApiResponse.ok();
    }

    @GetMapping("/evening-draft")
    public ApiResponse<ButlerService.EveningDraft> getEveningDraft() {
        return ApiResponse.ok(butlerService.buildEveningDraft());
    }

    @GetMapping("/rules")
    public ApiResponse<List<ButlerRuleConfig>> listRules() {
        return ApiResponse.ok(butlerService.listRuleConfigs());
    }

    @PutMapping("/rules/{ruleKey}")
    public ApiResponse<ButlerRuleConfig> updateRule(
            @PathVariable String ruleKey,
            @RequestBody ButlerService.UpdateRuleConfigRequest request
    ) {
        return ApiResponse.ok(butlerService.updateRuleConfig(ruleKey, request));
    }

    @GetMapping("/rule-logs")
    public ApiResponse<List<ButlerRuleLog>> listRuleLogs() {
        return ApiResponse.ok(butlerService.listRuleLogs());
    }
}
