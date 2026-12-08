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
@RequestMapping("/api/inbox")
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

    public record SaveNoteRequest(
            @NotBlank(message = "标题不能为空")
            @Size(max = 120, message = "标题不能超过 120 字")
            String title,
            @Size(max = 40, message = "标签不能超过 40 字")
            String tag,
            @Size(max = 4000, message = "正文不能超过 4000 字")
            String content
    ) {}

    @GetMapping("/thoughts")
    public ApiResponse<List<Thought>> list(
            @RequestParam(required = false) ThoughtStatus status,
            @RequestParam(required = false) ThoughtCategory category
    ) {
        return ApiResponse.ok(inboxService.listThoughts(status, category));
    }

    @PostMapping("/thoughts")
    public ApiResponse<Thought> create(@Valid @RequestBody CreateThoughtRequest request) {
        return ApiResponse.ok(inboxService.createThought(request.content(), request.category()));
    }

    @PatchMapping("/thoughts/{id}/status")
    public ApiResponse<Thought> updateStatus(@PathVariable Long id, @Valid @RequestBody UpdateStatusRequest request) {
        return ApiResponse.ok(inboxService.updateStatus(id, request.status()));
    }

    @PostMapping("/thoughts/{id}/promote")
    public ApiResponse<InboxService.PromoteResult> promote(
            @PathVariable Long id,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ApiResponse.ok(inboxService.promoteToFocusTask(id, date));
    }

    @PostMapping("/thoughts/{id}/to-note")
    public ApiResponse<InboxService.ConvertNoteResult> convertToNote(@PathVariable Long id) {
        return ApiResponse.ok(inboxService.convertToNote(id));
    }

    @DeleteMapping("/thoughts/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        inboxService.deleteThought(id);
        return ApiResponse.ok();
    }

    // ==================== 知识沉淀卡片 ====================

    @GetMapping("/notes")
    public ApiResponse<List<KnowledgeNote>> listNotes() {
        return ApiResponse.ok(inboxService.listNotes());
    }

    @PostMapping("/notes")
    public ApiResponse<KnowledgeNote> createNote(@Valid @RequestBody SaveNoteRequest request) {
        return ApiResponse.ok(inboxService.createNote(request.title(), request.tag(), request.content()));
    }

    @PutMapping("/notes/{id}")
    public ApiResponse<KnowledgeNote> updateNote(@PathVariable Long id, @Valid @RequestBody SaveNoteRequest request) {
        return ApiResponse.ok(inboxService.updateNote(id, request.title(), request.tag(), request.content()));
    }

    @DeleteMapping("/notes/{id}")
    public ApiResponse<Void> deleteNote(@PathVariable Long id) {
        inboxService.deleteNote(id);
        return ApiResponse.ok();
    }
}
