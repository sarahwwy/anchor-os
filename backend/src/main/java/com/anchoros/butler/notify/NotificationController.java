package com.anchoros.butler.notify;

import com.anchoros.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/butler/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    public record SaveChannelRequest(
            @Size(max = 24) String channelType,
            @NotBlank(message = "渠道名称不能为空") @Size(max = 80) String name,
            Boolean enabled,
            Boolean dailyBriefingEnabled,
            @Size(max = 5) String briefingTime,
            Boolean alertPushEnabled,
            Map<String, Object> config
    ) {}

    @GetMapping("/types")
    public ApiResponse<List<NotificationService.ChannelTypeDescriptor>> listTypes() {
        return ApiResponse.ok(notificationService.listSupportedTypes());
    }

    @GetMapping("/channels")
    public ApiResponse<List<NotificationService.ChannelView>> listChannels() {
        return ApiResponse.ok(notificationService.listChannels());
    }

    @PostMapping("/channels")
    public ApiResponse<NotificationService.ChannelView> createChannel(@Valid @RequestBody SaveChannelRequest req) {
        return ApiResponse.ok(notificationService.createChannel(
                req.channelType(), req.name(), req.enabled(),
                req.dailyBriefingEnabled(), req.briefingTime(),
                req.alertPushEnabled(), req.config()
        ));
    }

    @PutMapping("/channels/{id}")
    public ApiResponse<NotificationService.ChannelView> updateChannel(
            @PathVariable Long id,
            @Valid @RequestBody SaveChannelRequest req
    ) {
        return ApiResponse.ok(notificationService.updateChannel(
                id, req.name(), req.enabled(), req.dailyBriefingEnabled(),
                req.briefingTime(), req.alertPushEnabled(), req.config()
        ));
    }

    @DeleteMapping("/channels/{id}")
    public ApiResponse<Void> deleteChannel(@PathVariable Long id) {
        notificationService.deleteChannel(id);
        return ApiResponse.ok();
    }

    @PostMapping("/channels/{id}/test")
    public ApiResponse<NotificationLog> sendTest(
            @PathVariable Long id,
            @RequestParam(defaultValue = "false") boolean dryRun
    ) {
        return ApiResponse.ok(notificationService.sendTest(id, dryRun));
    }

    @PostMapping("/briefing/push")
    public ApiResponse<List<NotificationLog>> pushBriefing(
            @RequestParam(defaultValue = "false") boolean dryRun
    ) {
        return ApiResponse.ok(notificationService.pushDailyBriefingNow(dryRun));
    }

    @GetMapping("/logs")
    public ApiResponse<List<NotificationLog>> listLogs() {
        return ApiResponse.ok(notificationService.listRecentLogs());
    }
}
