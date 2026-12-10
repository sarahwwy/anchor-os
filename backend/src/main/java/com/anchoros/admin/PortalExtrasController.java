package com.anchoros.admin;

import com.anchoros.common.ApiResponse;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * 个人用户端读取系统公告、提交与查看个人意见反馈、浏览推荐习惯模板的接口。
 */
@RestController
@RequestMapping("/api/portal")
public class PortalExtrasController {

    private final AdminConsoleService service;

    public PortalExtrasController(AdminConsoleService service) {
        this.service = service;
    }

    @GetMapping("/announcements")
    public ApiResponse<List<SystemAnnouncement>> listPublishedAnnouncements() {
        return ApiResponse.ok(service.listPublishedAnnouncements());
    }

    @GetMapping("/feedbacks")
    public ApiResponse<List<UserFeedback>> listMyFeedbacks() {
        return ApiResponse.ok(service.listMyFeedbacks());
    }

    @PostMapping("/feedbacks")
    public ApiResponse<UserFeedback> submitFeedback(@RequestBody AdminConsoleService.FeedbackCreateRequest req) {
        return ApiResponse.ok(service.submitFeedback(req));
    }

    @GetMapping("/habit-templates")
    public ApiResponse<List<HabitTemplate>> listEnabledHabitTemplates() {
        return ApiResponse.ok(service.listEnabledHabitTemplates());
    }
}
