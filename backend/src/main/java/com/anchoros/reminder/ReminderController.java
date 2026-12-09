package com.anchoros.reminder;

import com.anchoros.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/reminders")
public class ReminderController {

    private final ReminderService reminderService;

    public ReminderController(ReminderService reminderService) {
        this.reminderService = reminderService;
    }

    public record SaveReminderRequest(
            @NotBlank(message = "提醒或备忘标题不能为空") @Size(max = 160) String title,
            @Size(max = 1500) String content,
            @Size(max = 24) String category,
            LocalDate remindDate,
            @Size(max = 5) String remindTime,
            @Size(max = 16) String repeatRule,
            @Size(max = 16) String priority,
            Boolean pinned,
            @Size(max = 2000) String attachmentUrls,
            @Size(max = 16) String status
    ) {}

    @GetMapping
    public ApiResponse<List<PersonalReminder>> listAll() {
        return ApiResponse.ok(reminderService.listAll());
    }

    @PostMapping
    public ApiResponse<PersonalReminder> create(@Valid @RequestBody SaveReminderRequest req) {
        return ApiResponse.ok(reminderService.create(
                req.title(), req.content(), req.category(), req.remindDate(),
                req.remindTime(), req.repeatRule(), req.priority(),
                req.pinned(), req.attachmentUrls()
        ));
    }

    @PutMapping("/{id}")
    public ApiResponse<PersonalReminder> update(
            @PathVariable Long id,
            @Valid @RequestBody SaveReminderRequest req
    ) {
        return ApiResponse.ok(reminderService.update(
                id, req.title(), req.content(), req.category(), req.remindDate(),
                req.remindTime(), req.repeatRule(), req.priority(),
                req.pinned(), req.attachmentUrls(), req.status()
        ));
    }

    @PostMapping("/{id}/complete")
    public ApiResponse<ReminderService.CompleteResult> complete(@PathVariable Long id) {
        return ApiResponse.ok(reminderService.complete(id));
    }

    @PostMapping("/{id}/snooze")
    public ApiResponse<PersonalReminder> snooze(
            @PathVariable Long id,
            @RequestParam(defaultValue = "1") int days
    ) {
        return ApiResponse.ok(reminderService.snooze(id, days));
    }

    @PatchMapping("/{id}/pin")
    public ApiResponse<PersonalReminder> togglePin(@PathVariable Long id) {
        return ApiResponse.ok(reminderService.togglePin(id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        reminderService.delete(id);
        return ApiResponse.ok();
    }
}
