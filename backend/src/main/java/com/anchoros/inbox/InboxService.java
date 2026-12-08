package com.anchoros.inbox;

import com.anchoros.common.ResourceNotFoundException;
import com.anchoros.mainline.FocusTask;
import com.anchoros.mainline.MainlineService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
public class InboxService {

    private final ThoughtRepository thoughtRepository;
    private final MainlineService mainlineService;

    public InboxService(ThoughtRepository thoughtRepository, MainlineService mainlineService) {
        this.thoughtRepository = thoughtRepository;
        this.mainlineService = mainlineService;
    }

    @Transactional(readOnly = true)
    public List<Thought> listThoughts(ThoughtStatus status, ThoughtCategory category) {
        if (status != null && category != null) {
            return thoughtRepository.findByStatusAndCategoryOrderByCreatedAtDesc(status, category);
        }
        if (status != null) {
            return thoughtRepository.findByStatusOrderByCreatedAtDesc(status);
        }
        if (category != null) {
            return thoughtRepository.findByCategoryOrderByCreatedAtDesc(category);
        }
        return thoughtRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional
    public Thought createThought(String content, ThoughtCategory category) {
        Thought thought = new Thought();
        thought.setContent(content.trim());
        thought.setCategory(category != null ? category : ThoughtCategory.IDEA);
        thought.setStatus(ThoughtStatus.PARKED);
        return thoughtRepository.save(thought);
    }

    @Transactional
    public Thought updateStatus(Long id, ThoughtStatus status) {
        Thought thought = thoughtRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("未找到该想法记录: " + id));
        thought.setStatus(status);
        return thoughtRepository.save(thought);
    }

    /**
     * 将倾倒箱中的想法一键提拔为今日主线聚焦任务，并在同一事务中更新想法状态。
     */
    @Transactional
    public PromoteResult promoteToFocusTask(Long id, LocalDate targetDate) {
        Thought thought = thoughtRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("未找到该想法记录: " + id));

        String raw = thought.getContent().trim();
        String taskTitle = raw.length() > 180 ? raw.substring(0, 180) + "..." : raw;
        FocusTask task = mainlineService.createTask(
                taskTitle,
                "来自思维倾倒箱",
                targetDate != null ? targetDate : LocalDate.now(),
                thought.getId()
        );

        thought.setStatus(ThoughtStatus.PROMOTED);
        thought.setPromotedTaskId(task.getId());
        Thought savedThought = thoughtRepository.save(thought);
        return new PromoteResult(savedThought, task);
    }

    @Transactional
    public void deleteThought(Long id) {
        if (!thoughtRepository.existsById(id)) {
            throw new ResourceNotFoundException("未找到该想法记录: " + id);
        }
        thoughtRepository.deleteById(id);
    }

    public record PromoteResult(Thought thought, FocusTask task) {}
}
