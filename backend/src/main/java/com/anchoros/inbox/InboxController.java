package com.anchoros.inbox;

import com.anchoros.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/inbox/thoughts")
public class InboxController {

    private final InboxService inboxService;

    public InboxController(InboxService inboxService) {
        this.inboxService = inboxService;
    }

    public record CreateThoughtRequest(
            @NotBlank(message = "内容不能为空")
            @Size(max = 1000, message = "单条想法不能超过 1000 字")
            String content,
            ThoughtCategory category
    ) {}

    public record UpdateStatusRequest(
            @NotNull(message = "状态不能为空")
            ThoughtStatus status
    ) {}

    @GetMapping
    public ApiResponse<List<Thought>> list(
            @RequestParam(required = false) ThoughtStatus status,
            @RequestParam(required = false) ThoughtCategory category
    ) {
        return ApiResponse.ok(inboxService.listThoughts(status, category));
    }

    @PostMapping
    public ApiResponse<Thought> create(@Valid @RequestBody CreateThoughtRequest request) {
        return ApiResponse.ok(inboxService.createThought(request.content(), request.category()));
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<Thought> updateStatus(@PathVariable Long id, @Valid @RequestBody UpdateStatusRequest request) {
        return ApiResponse.ok(inboxService.updateStatus(id, request.status()));
    }

    @PostMapping("/{id}/promote")
    public ApiResponse<InboxService.PromoteResult> promote(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ApiResponse.ok(inboxService.promoteToFocusTask(id, date));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        inboxService.deleteThought(id);
        return ApiResponse.ok();
    }
}
