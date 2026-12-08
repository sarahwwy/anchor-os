package com.anchoros.mainline;

import com.anchoros.common.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
public class MainlineService {

    private final MainlineGoalRepository goalRepository;
    private final FocusTaskRepository taskRepository;

    public MainlineService(MainlineGoalRepository goalRepository, FocusTaskRepository taskRepository) {
        this.goalRepository = goalRepository;
        this.taskRepository = taskRepository;
    }

    @Transactional
    public MainlineGoal getOrCreateActiveGoal() {
        return goalRepository.findFirstByActiveTrueOrderByUpdatedAtDesc()
                .orElseGet(() -> {
                    MainlineGoal goal = new MainlineGoal();
                    goal.setTitle("拿下下一份 Java 后端开发工作");
                    goal.setDescription("未来 2 周冻结一切支线，每天推进 1~3 件与求职直接相关的最小动作。");
                    goal.setStartDate(LocalDate.now());
                    goal.setActive(true);
                    return goalRepository.save(goal);
                });
    }

    @Transactional
    public MainlineGoal updateActiveGoal(String title, String description, LocalDate startDate) {
        MainlineGoal goal = getOrCreateActiveGoal();
        goal.setTitle(title.trim());
        goal.setDescription(description != null ? description.trim() : "");
        if (startDate != null) {
            goal.setStartDate(startDate);
        }
        return goalRepository.save(goal);
    }

    @Transactional(readOnly = true)
    public List<FocusTask> listTasksByDate(LocalDate date) {
        LocalDate target = date != null ? date : LocalDate.now();
        return taskRepository.findByFocusDateOrderByStatusAscCreatedAtAsc(target);
    }

    @Transactional
    public FocusTask createTask(String title, String notes, LocalDate focusDate, Long sourceThoughtId) {
        FocusTask task = new FocusTask();
        task.setTitle(title.trim());
        task.setNotes(notes != null ? notes.trim() : "");
        task.setFocusDate(focusDate != null ? focusDate : LocalDate.now());
        task.setSourceThoughtId(sourceThoughtId);
        task.setStatus(TaskStatus.TODO);
        return taskRepository.save(task);
    }

    @Transactional
    public FocusTask toggleTask(Long id) {
        FocusTask task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("未找到主线任务: " + id));
        if (task.getStatus() == TaskStatus.DONE) {
            task.setStatus(TaskStatus.TODO);
            task.setCompletedAt(null);
        } else {
            task.setStatus(TaskStatus.DONE);
            task.setCompletedAt(Instant.now());
        }
        return taskRepository.save(task);
    }

    @Transactional
    public FocusTask updateTask(Long id, String title, String notes) {
        FocusTask task = taskRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("未找到主线任务: " + id));
        task.setTitle(title.trim());
        if (notes != null) {
            task.setNotes(notes.trim());
        }
        return taskRepository.save(task);
    }

    @Transactional
    public void deleteTask(Long id) {
        if (!taskRepository.existsById(id)) {
            throw new ResourceNotFoundException("未找到主线任务: " + id);
        }
        taskRepository.deleteById(id);
    }
}
