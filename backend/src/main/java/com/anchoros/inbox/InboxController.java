package com.anchoros.inbox;

import com.anchoros.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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

    public record EvaluateThoughtRequest(
            @Min(1) @Max(5) Integer desireScore,
            @Min(1) @Max(5) Integer valueScore,
            @Size(max = 20) String effortLevel,
            @Size(max = 20) String conflictLevel,
            LocalDate coolingUntil,
            @Size(max = 30) String decisionOutcome,
            @Size(max = 500) String dropReason,
            @Size(max = 300) String goalStatement,
            @Size(max = 300) String mvpAction,
            @Size(max = 300) String stopLossRule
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

    public record SaveLearningRequest(
            @NotBlank(message = "学习主题不能为空")
            @Size(max = 120) String title,
            @Size(max = 30) String category,
            @Size(max = 20) String status,
            @Min(0) @Max(100) Integer progressPercent,
            @Size(max = 300) String resourceLink,
            @Size(max = 220) String nextAction,
            @Size(max = 1500) String notes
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

    @PutMapping("/thoughts/{id}/evaluate")
    public ApiResponse<Thought> evaluate(@PathVariable Long id, @Valid @RequestBody EvaluateThoughtRequest req) {
        return ApiResponse.ok(inboxService.evaluateThought(id, new InboxService.EvaluateInput(
                req.desireScore(),
                req.valueScore(),
                req.effortLevel(),
                req.conflictLevel(),
                req.coolingUntil(),
                req.decisionOutcome(),
                req.dropReason(),
                req.goalStatement(),
                req.mvpAction(),
                req.stopLossRule()
        )));
    }

    @PostMapping("/thoughts/{id}/incubate-milestone")
    public ApiResponse<InboxService.IncubateMilestoneResult> incubateMilestone(@PathVariable Long id) {
        return ApiResponse.ok(inboxService.incubateToMilestone(id));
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

    // ==================== 学习主题管理 (V2.1) ====================

    @GetMapping("/learning")
    public ApiResponse<List<LearningTopic>> listLearning() {
        return ApiResponse.ok(inboxService.listLearningTopics());
    }

    @PostMapping("/learning")
    public ApiResponse<LearningTopic> createLearning(@Valid @RequestBody SaveLearningRequest req) {
        return ApiResponse.ok(inboxService.createLearningTopic(
                req.title(), req.category(), req.status(), req.progressPercent(),
                req.resourceLink(), req.nextAction(), req.notes()
        ));
    }

    @PutMapping("/learning/{id}")
    public ApiResponse<LearningTopic> updateLearning(@PathVariable Long id, @Valid @RequestBody SaveLearningRequest req) {
        return ApiResponse.ok(inboxService.updateLearningTopic(
                id, req.title(), req.category(), req.status(), req.progressPercent(),
                req.resourceLink(), req.nextAction(), req.notes()
        ));
    }

    @DeleteMapping("/learning/{id}")
    public ApiResponse<Void> deleteLearning(@PathVariable Long id) {
        inboxService.deleteLearningTopic(id);
        return ApiResponse.ok();
    }
}
