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
    private final KnowledgeNoteRepository noteRepository;
    private final MainlineService mainlineService;

    public InboxService(
            ThoughtRepository thoughtRepository,
            KnowledgeNoteRepository noteRepository,
            MainlineService mainlineService
    ) {
        this.thoughtRepository = thoughtRepository;
        this.noteRepository = noteRepository;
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
                "来自想法停车场一键提拔",
                targetDate != null ? targetDate : LocalDate.now(),
                thought.getId(),
                "停车场",
                1
        );

        thought.setStatus(ThoughtStatus.PROMOTED);
        thought.setPromotedTaskId(task.getId());
        Thought savedThought = thoughtRepository.save(thought);
        return new PromoteResult(savedThought, task);
    }

    /**
     * 将想法停车场中的条目一键沉淀为知识卡片，并将原想法状态更新为 NOTED。
     */
    @Transactional
    public ConvertNoteResult convertToNote(Long id) {
        Thought thought = thoughtRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("未找到该想法记录: " + id));

        String raw = thought.getContent().trim();
        String title = raw.length() > 24 ? raw.substring(0, 24) + "..." : raw;
        String tag = switch (thought.getCategory()) {
            case IDEA -> "想法沉淀";
            case WORK -> "工作沉淀";
            case LIFE -> "生活沉淀";
            case MOOD -> "情绪觉察";
        };

        KnowledgeNote note = new KnowledgeNote();
        note.setTitle(title);
        note.setTag(tag);
        note.setContent(raw);
        note.setSourceThoughtId(thought.getId());
        KnowledgeNote savedNote = noteRepository.save(note);

        thought.setStatus(ThoughtStatus.NOTED);
        Thought savedThought = thoughtRepository.save(thought);
        return new ConvertNoteResult(savedThought, savedNote);
    }

    @Transactional
    public void deleteThought(Long id) {
        if (!thoughtRepository.existsById(id)) {
            throw new ResourceNotFoundException("未找到该想法记录: " + id);
        }
        thoughtRepository.deleteById(id);
    }

    // ==================== 知识沉淀卡片 ====================

    @Transactional(readOnly = true)
    public List<KnowledgeNote> listNotes() {
        return noteRepository.findAllByOrderByUpdatedAtDesc();
    }

    @Transactional
    public KnowledgeNote createNote(String title, String tag, String content) {
        KnowledgeNote note = new KnowledgeNote();
        note.setTitle(title.trim());
        note.setTag(tag != null && !tag.isBlank() ? tag.trim() : "知识沉淀");
        note.setContent(content != null ? content.trim() : "");
        return noteRepository.save(note);
    }

    @Transactional
    public KnowledgeNote updateNote(Long id, String title, String tag, String content) {
        KnowledgeNote note = noteRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("未找到知识卡片: " + id));
        note.setTitle(title.trim());
        if (tag != null && !tag.isBlank()) {
            note.setTag(tag.trim());
        }
        if (content != null) {
            note.setContent(content.trim());
        }
        return noteRepository.save(note);
    }

    @Transactional
    public void deleteNote(Long id) {
        if (!noteRepository.existsById(id)) {
            throw new ResourceNotFoundException("未找到知识卡片: " + id);
        }
        noteRepository.deleteById(id);
    }

    public record PromoteResult(Thought thought, FocusTask task) {}

    public record ConvertNoteResult(Thought thought, KnowledgeNote note) {}
}
