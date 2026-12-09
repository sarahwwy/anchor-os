package com.anchoros.reminder;

import com.anchoros.auth.UserContext;
import com.anchoros.common.ResourceNotFoundException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * 通用个人提醒与备忘录服务（支持周期顺延、稍后提醒、置顶与附件）。
 */
@Service
public class ReminderService {

    private static final Set<String> CATEGORIES = Set.of("GENERAL", "MEDICAL", "LIFE", "FINANCE", "WORK", "BIRTHDAY");
    private static final Set<String> REPEAT_RULES = Set.of("NONE", "DAILY", "WEEKLY", "MONTHLY", "YEARLY");
    private static final Set<String> PRIORITIES = Set.of("NORMAL", "HIGH");

    private final PersonalReminderMapper reminderMapper;

    public ReminderService(PersonalReminderMapper reminderMapper) {
        this.reminderMapper = reminderMapper;
    }

    public record CompleteResult(PersonalReminder reminder, boolean rolledToNext, String hint) {}

    public List<PersonalReminder> listAll() {
        Long uid = UserContext.currentUserId();
        List<PersonalReminder> all = reminderMapper.selectList(
                new LambdaQueryWrapper<PersonalReminder>().eq(PersonalReminder::getUserId, uid)
        );
        all.sort(Comparator
                .comparing((PersonalReminder r) -> "DONE".equals(r.getStatus()))
                .thenComparing((PersonalReminder r) -> !r.isPinned())
                .thenComparing(PersonalReminder::getRemindDate, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(PersonalReminder::getRemindTime, Comparator.nullsLast(Comparator.naturalOrder()))
                .thenComparing(PersonalReminder::getId, Comparator.reverseOrder()));
        return all;
    }

    @Transactional
    public PersonalReminder create(
            String title,
            String content,
            String category,
            LocalDate remindDate,
            String remindTime,
            String repeatRule,
            String priority,
            Boolean pinned,
            String attachmentUrls
    ) {
        PersonalReminder r = new PersonalReminder();
        r.setUserId(UserContext.currentUserId());
        applyFields(r, title, content, category, remindDate, remindTime, repeatRule, priority, pinned, attachmentUrls);
        r.setStatus("PENDING");
        Instant now = Instant.now();
        r.setCreatedAt(now);
        r.setUpdatedAt(now);
        reminderMapper.insert(r);
        return r;
    }

    @Transactional
    public PersonalReminder update(
            Long id,
            String title,
            String content,
            String category,
            LocalDate remindDate,
            String remindTime,
            String repeatRule,
            String priority,
            Boolean pinned,
            String attachmentUrls,
            String status
    ) {
        PersonalReminder r = getOrThrow(id);
        applyFields(r, title, content, category, remindDate, remindTime, repeatRule, priority, pinned, attachmentUrls);
        if (status != null && ("PENDING".equalsIgnoreCase(status) || "DONE".equalsIgnoreCase(status))) {
            r.setStatus(status.toUpperCase());
        }
        r.setUpdatedAt(Instant.now());
        reminderMapper.updateById(r);
        return r;
    }

    @Transactional
    public CompleteResult complete(Long id) {
        PersonalReminder r = getOrThrow(id);
        String rule = r.getRepeatRule() != null ? r.getRepeatRule().toUpperCase() : "NONE";
        if (!"NONE".equals(rule) && "PENDING".equals(r.getStatus())) {
            LocalDate base = r.getRemindDate() != null ? r.getRemindDate() : LocalDate.now();
            LocalDate next = switch (rule) {
                case "DAILY" -> base.plusDays(1);
                case "WEEKLY" -> base.plusWeeks(1);
                case "MONTHLY" -> base.plusMonths(1);
                case "YEARLY" -> base.plusYears(1);
                default -> base;
            };
            r.setRemindDate(next);
            r.setUpdatedAt(Instant.now());
            reminderMapper.updateById(r);
            return new CompleteResult(r, true, "已完成本次，周期提醒已自动顺延至 " + next);
        }

        if ("DONE".equals(r.getStatus())) {
            r.setStatus("PENDING");
            r.setUpdatedAt(Instant.now());
            reminderMapper.updateById(r);
            return new CompleteResult(r, false, "已恢复为待提醒状态");
        }

        r.setStatus("DONE");
        r.setUpdatedAt(Instant.now());
        reminderMapper.updateById(r);
        return new CompleteResult(r, false, "已完成该条提醒");
    }

    @Transactional
    public PersonalReminder snooze(Long id, int days) {
        PersonalReminder r = getOrThrow(id);
        int delta = Math.max(1, Math.min(365, days));
        LocalDate base = r.getRemindDate() != null && !r.getRemindDate().isBefore(LocalDate.now())
                ? r.getRemindDate()
                : LocalDate.now();
        r.setRemindDate(base.plusDays(delta));
        r.setStatus("PENDING");
        r.setUpdatedAt(Instant.now());
        reminderMapper.updateById(r);
        return r;
    }

    @Transactional
    public PersonalReminder togglePin(Long id) {
        PersonalReminder r = getOrThrow(id);
        r.setPinned(!r.isPinned());
        r.setUpdatedAt(Instant.now());
        reminderMapper.updateById(r);
        return r;
    }

    @Transactional
    public void delete(Long id) {
        getOrThrow(id);
        reminderMapper.deleteById(id);
    }

    private PersonalReminder getOrThrow(Long id) {
        Long uid = UserContext.currentUserId();
        PersonalReminder r = reminderMapper.selectById(id);
        if (r == null || !uid.equals(r.getUserId())) {
            throw new ResourceNotFoundException("未找到提醒备忘: " + id);
        }
        return r;
    }

    private void applyFields(
            PersonalReminder r,
            String title,
            String content,
            String category,
            LocalDate remindDate,
            String remindTime,
            String repeatRule,
            String priority,
            Boolean pinned,
            String attachmentUrls
    ) {
        r.setTitle(title.trim());
        r.setContent(content != null ? content.trim() : "");
        String cat = category != null ? category.trim().toUpperCase() : "GENERAL";
        r.setCategory(CATEGORIES.contains(cat) ? cat : "GENERAL");
        r.setRemindDate(remindDate);
        String time = remindTime != null ? remindTime.trim() : "";
        r.setRemindTime(time.matches("\\d{2}:\\d{2}") ? time : null);
        String rule = repeatRule != null ? repeatRule.trim().toUpperCase() : "NONE";
        r.setRepeatRule(REPEAT_RULES.contains(rule) ? rule : "NONE");
        String prio = priority != null ? priority.trim().toUpperCase() : "NORMAL";
        r.setPriority(PRIORITIES.contains(prio) ? prio : "NORMAL");
        if (pinned != null) {
            r.setPinned(pinned);
        }
        r.setAttachmentUrls(attachmentUrls != null ? attachmentUrls.trim() : "");
    }
}
