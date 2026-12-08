package com.anchoros.inbox;

import com.anchoros.common.ResourceNotFoundException;
import com.anchoros.mainline.FocusTask;
import com.anchoros.mainline.MainlineService;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
public class InboxService {

    private final ThoughtMapper thoughtMapper;
    private final KnowledgeNoteMapper noteMapper;
    private final MainlineService mainlineService;

    public InboxService(
            ThoughtMapper thoughtMapper,
            KnowledgeNoteMapper noteMapper,
            MainlineService mainlineService
    ) {
        this.thoughtMapper = thoughtMapper;
        this.noteMapper = noteMapper;
        this.mainlineService = mainlineService;
    }

    @Transactional(readOnly = true)
    public List<Thought> listThoughts(ThoughtStatus status, ThoughtCategory category) {
        LambdaQueryWrapper<Thought> wrapper = Wrappers.<Thought>lambdaQuery()
                .orderByDesc(Thought::getCreatedAt);
        if (status != null) {
            wrapper.eq(Thought::getStatus, status);
        }
        if (category != null) {
            wrapper.eq(Thought::getCategory, category);
        }
        return thoughtMapper.selectList(wrapper);
    }

    @Transactional
    public Thought createThought(String content, ThoughtCategory category) {
        Instant now = Instant.now();
        Thought thought = new Thought();
        thought.setContent(content.trim());
        thought.setCategory(category != null ? category : ThoughtCategory.IDEA);
        thought.setStatus(ThoughtStatus.PARKED);
        thought.setCreatedAt(now);
        thought.setUpdatedAt(now);
        thoughtMapper.insert(thought);
        return thought;
    }

    @Transactional
    public Thought updateStatus(Long id, ThoughtStatus status) {
        Thought thought = thoughtMapper.selectById(id);
        if (thought == null) {
            throw new ResourceNotFoundException("未找到该想法记录: " + id);
        }
        thought.setStatus(status);
        thought.setUpdatedAt(Instant.now());
        thoughtMapper.updateById(thought);
        return thought;
    }

    @Transactional
    public PromoteResult promoteToFocusTask(Long id, LocalDate targetDate) {
        Thought thought = thoughtMapper.selectById(id);
        if (thought == null) {
            throw new ResourceNotFoundException("未找到该想法记录: " + id);
        }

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
        thought.setUpdatedAt(Instant.now());
        thoughtMapper.updateById(thought);
        return new PromoteResult(thought, task);
    }

    @Transactional
    public ConvertNoteResult convertToNote(Long id) {
        Thought thought = thoughtMapper.selectById(id);
        if (thought == null) {
            throw new ResourceNotFoundException("未找到该想法记录: " + id);
        }

        String raw = thought.getContent().trim();
        String title = raw.length() > 24 ? raw.substring(0, 24) + "..." : raw;
        String tag = switch (thought.getCategory()) {
            case IDEA -> "想法沉淀";
            case WORK -> "工作沉淀";
            case LIFE -> "生活沉淀";
            case MOOD -> "情绪觉察";
        };

        Instant now = Instant.now();
        KnowledgeNote note = new KnowledgeNote();
        note.setTitle(title);
        note.setTag(tag);
        note.setContent(raw);
        note.setSourceThoughtId(thought.getId());
        note.setCreatedAt(now);
        note.setUpdatedAt(now);
        noteMapper.insert(note);

        thought.setStatus(ThoughtStatus.NOTED);
        thought.setUpdatedAt(now);
        thoughtMapper.updateById(thought);
        return new ConvertNoteResult(thought, note);
    }

    @Transactional
    public void deleteThought(Long id) {
        if (thoughtMapper.deleteById(id) == 0) {
            throw new ResourceNotFoundException("未找到该想法记录: " + id);
        }
    }

    // ==================== 知识沉淀卡片 ====================

    @Transactional(readOnly = true)
    public List<KnowledgeNote> listNotes() {
        return noteMapper.selectList(
                Wrappers.<KnowledgeNote>lambdaQuery().orderByDesc(KnowledgeNote::getUpdatedAt)
        );
    }

    @Transactional
    public KnowledgeNote createNote(String title, String tag, String content) {
        Instant now = Instant.now();
        KnowledgeNote note = new KnowledgeNote();
        note.setTitle(title.trim());
        note.setTag(tag != null && !tag.isBlank() ? tag.trim() : "知识沉淀");
        note.setContent(content != null ? content.trim() : "");
        note.setCreatedAt(now);
        note.setUpdatedAt(now);
        noteMapper.insert(note);
        return note;
    }

    @Transactional
    public KnowledgeNote updateNote(Long id, String title, String tag, String content) {
        KnowledgeNote note = noteMapper.selectById(id);
        if (note == null) {
            throw new ResourceNotFoundException("未找到知识卡片: " + id);
        }
        note.setTitle(title.trim());
        if (tag != null && !tag.isBlank()) {
            note.setTag(tag.trim());
        }
        if (content != null) {
            note.setContent(content.trim());
        }
        note.setUpdatedAt(Instant.now());
        noteMapper.updateById(note);
        return note;
    }

    @Transactional
    public void deleteNote(Long id) {
        if (noteMapper.deleteById(id) == 0) {
            throw new ResourceNotFoundException("未找到知识卡片: " + id);
        }
    }

    public record PromoteResult(Thought thought, FocusTask task) {}

    public record ConvertNoteResult(Thought thought, KnowledgeNote note) {}
}
