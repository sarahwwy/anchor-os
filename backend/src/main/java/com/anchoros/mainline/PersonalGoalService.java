package com.anchoros.mainline;

import com.anchoros.auth.UserContext;
import com.anchoros.common.ResourceNotFoundException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class PersonalGoalService {

    private final PersonalGoalMapper goalMapper;
    private final PersonalGoalTaskMapper taskMapper;

    public PersonalGoalService(PersonalGoalMapper goalMapper, PersonalGoalTaskMapper taskMapper) {
        this.goalMapper = goalMapper;
        this.taskMapper = taskMapper;
    }

    public record GoalRequest(
            String title,
            String description,
            String category,
            String status,
            LocalDate deadline,
            Integer progressPercent
    ) {}

    public record TaskRequest(String title, String status) {}

    public record GoalView(
            Long id,
            String title,
            String description,
            String category,
            String status,
            LocalDate deadline,
            int progressPercent,
            Instant createdAt,
            List<PersonalGoalTask> tasks
    ) {}

    @Transactional(readOnly = true)
    public List<GoalView> listGoals(String statusFilter) {
        Long uid = UserContext.currentUserId();
        LambdaQueryWrapper<PersonalGoal> q = new LambdaQueryWrapper<PersonalGoal>()
                .eq(PersonalGoal::getUserId, uid)
                .orderByDesc(PersonalGoal::getId);
        if (statusFilter != null && !statusFilter.isBlank() && !"ALL".equalsIgnoreCase(statusFilter)) {
            q.eq(PersonalGoal::getStatus, statusFilter.toUpperCase(Locale.ROOT));
        }
        List<PersonalGoal> goals = goalMapper.selectList(q);
        if (goals.isEmpty()) return List.of();

        List<Long> goalIds = goals.stream().map(PersonalGoal::getId).toList();
        List<PersonalGoalTask> allTasks = taskMapper.selectList(
                new LambdaQueryWrapper<PersonalGoalTask>()
                        .in(PersonalGoalTask::getGoalId, goalIds)
                        .orderByAsc(PersonalGoalTask::getSortOrder)
                        .orderByAsc(PersonalGoalTask::getId)
        );
        Map<Long, List<PersonalGoalTask>> byGoal = new HashMap<>();
        for (PersonalGoalTask t : allTasks) {
            byGoal.computeIfAbsent(t.getGoalId(), k -> new ArrayList<>()).add(t);
        }

        return goals.stream()
                .map(g -> new GoalView(
                        g.getId(), g.getTitle(), g.getDescription(), g.getCategory(),
                        g.getStatus(), g.getDeadline(), g.getProgressPercent(),
                        g.getCreatedAt(), byGoal.getOrDefault(g.getId(), List.of())
                ))
                .toList();
    }

    @Transactional
    public PersonalGoal createGoal(GoalRequest req) {
        if (req == null || req.title() == null || req.title().isBlank()) {
            throw new IllegalArgumentException("目标标题不能为空");
        }
        Instant now = Instant.now();
        PersonalGoal g = new PersonalGoal();
        g.setUserId(UserContext.currentUserId());
        g.setTitle(req.title().trim());
        g.setDescription(req.description() != null ? req.description().trim() : "");
        g.setCategory(req.category() != null && !req.category().isBlank() ? req.category().trim() : "个人成长");
        g.setStatus(normalizeGoalStatus(req.status()));
        g.setDeadline(req.deadline());
        g.setProgressPercent(req.progressPercent() != null ? Math.clamp(req.progressPercent(), 0, 100) : 0);
        g.setCreatedAt(now);
        g.setUpdatedAt(now);
        goalMapper.insert(g);
        return g;
    }

    @Transactional
    public PersonalGoal updateGoal(Long id, GoalRequest req) {
        PersonalGoal g = getOwnedGoal(id);
        if (req.title() != null && !req.title().isBlank()) g.setTitle(req.title().trim());
        if (req.description() != null) g.setDescription(req.description().trim());
        if (req.category() != null) g.setCategory(req.category().trim());
        if (req.status() != null) g.setStatus(normalizeGoalStatus(req.status()));
        if (req.deadline() != null) g.setDeadline(req.deadline());
        if (req.progressPercent() != null) g.setProgressPercent(Math.clamp(req.progressPercent(), 0, 100));
        g.setUpdatedAt(Instant.now());
        goalMapper.updateById(g);
        return g;
    }

    @Transactional
    public void deleteGoal(Long id) {
        getOwnedGoal(id);
        taskMapper.delete(new LambdaQueryWrapper<PersonalGoalTask>().eq(PersonalGoalTask::getGoalId, id));
        goalMapper.deleteById(id);
    }

    @Transactional
    public PersonalGoalTask addTask(Long goalId, TaskRequest req) {
        getOwnedGoal(goalId);
        if (req == null || req.title() == null || req.title().isBlank()) {
            throw new IllegalArgumentException("子任务标题不能为空");
        }
        long cnt = taskMapper.selectCount(new LambdaQueryWrapper<PersonalGoalTask>().eq(PersonalGoalTask::getGoalId, goalId));
        PersonalGoalTask t = new PersonalGoalTask();
        t.setGoalId(goalId);
        t.setTitle(req.title().trim());
        t.setStatus(normalizeTaskStatus(req.status()));
        t.setSortOrder((int) cnt);
        t.setCreatedAt(Instant.now());
        taskMapper.insert(t);
        recomputeProgress(goalId);
        return t;
    }

    @Transactional
    public PersonalGoalTask updateTaskStatus(Long taskId, String status) {
        PersonalGoalTask t = taskMapper.selectById(taskId);
        if (t == null) throw new ResourceNotFoundException("未找到子任务: " + taskId);
        getOwnedGoal(t.getGoalId());
        t.setStatus(normalizeTaskStatus(status));
        taskMapper.updateById(t);
        recomputeProgress(t.getGoalId());
        return t;
    }

    @Transactional
    public void deleteTask(Long taskId) {
        PersonalGoalTask t = taskMapper.selectById(taskId);
        if (t == null) throw new ResourceNotFoundException("未找到子任务: " + taskId);
        Long goalId = t.getGoalId();
        getOwnedGoal(goalId);
        taskMapper.deleteById(taskId);
        recomputeProgress(goalId);
    }

    private PersonalGoal getOwnedGoal(Long goalId) {
        Long uid = UserContext.currentUserId();
        PersonalGoal g = goalMapper.selectById(goalId);
        if (g == null || !uid.equals(g.getUserId())) {
            throw new ResourceNotFoundException("未找到目标: " + goalId);
        }
        return g;
    }

    private void recomputeProgress(Long goalId) {
        PersonalGoal g = goalMapper.selectById(goalId);
        if (g == null) return;
        List<PersonalGoalTask> list = taskMapper.selectList(
                new LambdaQueryWrapper<PersonalGoalTask>().eq(PersonalGoalTask::getGoalId, goalId)
        );
        if (!list.isEmpty()) {
            long done = list.stream().filter(t -> "DONE".equals(t.getStatus())).count();
            int pct = (int) Math.round((done * 100.0) / list.size());
            g.setProgressPercent(pct);
            if (pct == 100 && "ACTIVE".equals(g.getStatus())) {
                g.setStatus("COMPLETED");
            }
            g.setUpdatedAt(Instant.now());
            goalMapper.updateById(g);
        }
    }

    private static String normalizeGoalStatus(String s) {
        if (s == null || s.isBlank()) return "ACTIVE";
        String u = s.trim().toUpperCase(Locale.ROOT);
        return Set.of("ACTIVE", "COMPLETED", "ABANDONED").contains(u) ? u : "ACTIVE";
    }

    private static String normalizeTaskStatus(String s) {
        if (s == null || s.isBlank()) return "TODO";
        String u = s.trim().toUpperCase(Locale.ROOT);
        return Set.of("TODO", "DOING", "DONE").contains(u) ? u : "TODO";
    }
}
