package com.anchoros.butler.ai;

import com.anchoros.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/butler/ai")
public class ButlerAssistantController {

    private final ButlerAssistantService assistantService;

    public ButlerAssistantController(ButlerAssistantService assistantService) {
        this.assistantService = assistantService;
    }

    public record SaveAiConfigRequest(
            Boolean enabled,
            @Size(max = 60) String providerName,
            @Size(max = 300) String apiBaseUrl,
            @Size(max = 300) String apiKey,
            @Size(max = 120) String modelName,
            Boolean shareFinanceData
    ) {}

    public record ChatRequest(
            @NotBlank(message = "请输入想对管家说的话") @Size(max = 1000) String message
    ) {}

    public record ExecuteActionRequest(
            @NotBlank(message = "动作类型不能为空") String type,
            Map<String, Object> payload
    ) {}

    @GetMapping("/config")
    public ApiResponse<ButlerAssistantService.AiConfigView> getConfig() {
        return ApiResponse.ok(assistantService.getConfigView());
    }

    @PutMapping("/config")
    public ApiResponse<ButlerAssistantService.AiConfigView> saveConfig(@Valid @RequestBody SaveAiConfigRequest req) {
        return ApiResponse.ok(assistantService.saveConfig(
                req.enabled(), req.providerName(), req.apiBaseUrl(),
                req.apiKey(), req.modelName(), req.shareFinanceData()
        ));
    }

    @PostMapping("/chat")
    public ApiResponse<ButlerAssistantService.ChatResponse> chat(@Valid @RequestBody ChatRequest req) {
        return ApiResponse.ok(assistantService.chat(req.message()));
    }

    @PostMapping("/execute")
    public ApiResponse<ButlerAssistantService.ExecuteResult> execute(@Valid @RequestBody ExecuteActionRequest req) {
        return ApiResponse.ok(assistantService.executeAction(req.type(), req.payload()));
    }
}
