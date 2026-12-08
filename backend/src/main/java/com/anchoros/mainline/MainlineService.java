package com.anchoros.mainline;

import com.anchoros.common.ResourceNotFoundException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class MainlineService {

    private final MainlineGoalMapper goalMapper;
    private final FocusTaskMapper taskMapper;
    private final MilestoneMapper milestoneMapper;
    private final MilestoneStepMapper stepMapper;

    public MainlineService(
            MainlineGoalMapper goalMapper,
            FocusTaskMapper taskMapper,
            MilestoneMapper milestoneMapper,
            MilestoneStepMapper stepMapper
    ) {
        this.goalMapper = goalMapper;
        this.taskMapper = taskMapper;
        this.milestoneMapper = milestoneMapper;
        this.stepMapper = stepMapper;
    }

    public record MilestoneView(
            Long id,
            String code,
            String title,
            String dueLabel,
            List<MilestoneStep> steps
    ) {}

    @Transactional
    public MainlineGoal getOrCreateActiveGoal() {
        List<MainlineGoal> activeList = goalMapper.selectList(
                Wrappers.<MainlineGoal>lambdaQuery()
                        .eq(MainlineGoal::isActive, true)
                        .orderByDesc(MainlineGoal::getUpdatedAt)
                        .last("LIMIT 1")
        );
        if (!activeList.isEmpty()) {
            return activeList.getFirst();
        }
        Instant now = Instant.now();
        MainlineGoal goal = new MainlineGoal();
        goal.setTitle("拿下下一份 Java 后端核心开发 Offer");
        goal.setDescription("未来 3 周冻结副业与新语言焦虑，每天只推进 1~3 件求职最小动作，其余想法统一停放至停车场。");
        goal.setStartDate(LocalDate.now());
        goal.setTargetDate(LocalDate.now().plusWeeks(3));
        goal.setActive(true);
        goal.setCreatedAt(now);
        goal.setUpdatedAt(now);
        goalMapper.insert(goal);
        return goal;
    }

    @Transactional
    public MainlineGoal updateActiveGoal(String title, String description, LocalDate startDate, LocalDate targetDate) {
        MainlineGoal goal = getOrCreateActiveGoal();
        goal.setTitle(title.trim());
        goal.setDescription(description != null ? description.trim() : "");
        if (startDate != null) {
            goal.setStartDate(startDate);
        }
        goal.setTargetDate(targetDate);
        goal.setUpdatedAt(Instant.now());
        goalMapper.updateById(goal);
        return goal;
    }

    @Transactional(readOnly = true)
    public List<FocusTask> listTasksByDate(LocalDate date) {
        LocalDate target = date != null ? date : LocalDate.now();
        return taskMapper.selectList(
                Wrappers.<FocusTask>lambdaQuery()
                        .eq(FocusTask::getFocusDate, target)
                        .orderByDesc(FocusTask::getStatus)
                        .orderByAsc(FocusTask::getCreatedAt)
        );
    }

    @Transactional
    public FocusTask createTask(String title, String notes, LocalDate focusDate, Long sourceThoughtId) {
        return createTask(title, notes, focusDate, sourceThoughtId, null, 1);
    }

    @Transactional
    public FocusTask createTask(
            String title,
            String notes,
            LocalDate focusDate,
            Long sourceThoughtId,
            String originLabel,
            Integer estimatedPomodoros
    ) {
        FocusTask task = new FocusTask();
        task.setTitle(title.trim());
        task.setNotes(notes != null ? notes.trim() : "");
        task.setFocusDate(focusDate != null ? focusDate : LocalDate.now());
        task.setSourceThoughtId(sourceThoughtId);
        if (originLabel != null && !originLabel.isBlank()) {
            task.setOriginLabel(originLabel.trim());
        } else {
            task.setOriginLabel(sourceThoughtId != null ? "停车场" : "今日规划");
        }
        task.setEstimatedPomodoros(estimatedPomodoros != null && estimatedPomodoros >= 1 ? estimatedPomodoros : 1);
        task.setCompletedPomodoros(0);
        task.setStatus(TaskStatus.TODO);
        task.setCreatedAt(Instant.now());
        taskMapper.insert(task);
        return task;
    }

    @Transactional
    public FocusTask toggleTask(Long id) {
        FocusTask task = taskMapper.selectById(id);
        if (task == null) {
            throw new ResourceNotFoundException("未找到主线任务: " + id);
        }
        if (task.getStatus() == TaskStatus.DONE) {
            task.setStatus(TaskStatus.TODO);
            task.setCompletedAt(null);
        } else {
            task.setStatus(TaskStatus.DONE);
            task.setCompletedAt(Instant.now());
        }
        taskMapper.updateById(task);
        return task;
    }

    @Transactional
    public FocusTask incrementPomodoro(Long id) {
        FocusTask task = taskMapper.selectById(id);
        if (task == null) {
            throw new ResourceNotFoundException("未找到主线任务: " + id);
        }
        task.setCompletedPomodoros(task.getCompletedPomodoros() + 1);
        taskMapper.updateById(task);
        return task;
    }

    @Transactional
    public FocusTask updateTask(Long id, String title, String notes) {
        FocusTask task = taskMapper.selectById(id);
        if (task == null) {
            throw new ResourceNotFoundException("未找到主线任务: " + id);
        }
        task.setTitle(title.trim());
        if (notes != null) {
            task.setNotes(notes.trim());
        }
        taskMapper.updateById(task);
        return task;
    }

    @Transactional
    public void deleteTask(Long id) {
        if (taskMapper.deleteById(id) == 0) {
            throw new ResourceNotFoundException("未找到主线任务: " + id);
        }
    }

    // ==================== 阶段里程碑 ====================

    @Transactional(readOnly = true)
    public List<MilestoneView> listMilestones() {
        List<Milestone> milestones = milestoneMapper.selectList(
                Wrappers.<Milestone>lambdaQuery()
                        .orderByAsc(Milestone::getSortOrder)
                        .orderByAsc(Milestone::getId)
        );
        Map<Long, List<MilestoneStep>> groupedSteps = stepMapper.selectList(
                        Wrappers.<MilestoneStep>lambdaQuery()
                                .orderByAsc(MilestoneStep::getSortOrder)
                                .orderByAsc(MilestoneStep::getId)
                )
                .stream()
                .collect(Collectors.groupingBy(MilestoneStep::getMilestoneId));

        return milestones.stream()
                .map(m -> new MilestoneView(
                        m.getId(),
                        m.getCode(),
                        m.getTitle(),
                        m.getDueLabel(),
                        groupedSteps.getOrDefault(m.getId(), List.of())
                ))
                .toList();
    }

    @Transactional
    public Milestone createMilestone(String code, String title, String dueLabel, int sortOrder) {
        Milestone m = new Milestone();
        m.setCode(code.trim());
        m.setTitle(title.trim());
        m.setDueLabel(dueLabel != null ? dueLabel.trim() : "");
        m.setSortOrder(sortOrder);
        m.setCreatedAt(Instant.now());
        milestoneMapper.insert(m);
        return m;
    }

    @Transactional
    public MilestoneStep addStep(Long milestoneId, String text) {
        if (milestoneMapper.selectById(milestoneId) == null) {
            throw new ResourceNotFoundException("未找到里程碑: " + milestoneId);
        }
        long existingCount = stepMapper.selectCount(
                Wrappers.<MilestoneStep>lambdaQuery().eq(MilestoneStep::getMilestoneId, milestoneId)
        );
        MilestoneStep step = new MilestoneStep();
        step.setMilestoneId(milestoneId);
        step.setText(text.trim());
        step.setDone(false);
        step.setSortOrder((int) existingCount);
        step.setCreatedAt(Instant.now());
        stepMapper.insert(step);
        return step;
    }

    @Transactional
    public MilestoneStep toggleStep(Long stepId) {
        MilestoneStep step = stepMapper.selectById(stepId);
        if (step == null) {
            throw new ResourceNotFoundException("未找到里程碑步骤: " + stepId);
        }
        step.setDone(!step.isDone());
        stepMapper.updateById(step);
        return step;
    }

    @Transactional
    public FocusTask pushStepToToday(Long stepId) {
        MilestoneStep step = stepMapper.selectById(stepId);
        if (step == null) {
            throw new ResourceNotFoundException("未找到里程碑步骤: " + stepId);
        }
        Milestone milestone = milestoneMapper.selectById(step.getMilestoneId());
        if (milestone == null) {
            throw new ResourceNotFoundException("未找到里程碑: " + step.getMilestoneId());
        }
        String origin = "里程碑 " + milestone.getCode();
        return createTask(
                step.getText(),
                "拆解自 " + milestone.getCode() + " · " + milestone.getTitle(),
                LocalDate.now(),
                null,
                origin,
                1
        );
    }
}
