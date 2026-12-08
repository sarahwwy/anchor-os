package com.anchoros.inbox;

import com.anchoros.common.ResourceNotFoundException;
import com.anchoros.mainline.FocusTask;
import com.anchoros.mainline.MainlineService;
import com.anchoros.mainline.Milestone;
import com.anchoros.mainline.MilestoneMapper;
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
    private final LearningTopicMapper learningMapper;
    private final MilestoneMapper milestoneMapper;
    private final MainlineService mainlineService;

    public InboxService(
            ThoughtMapper thoughtMapper,
            KnowledgeNoteMapper noteMapper,
            LearningTopicMapper learningMapper,
            MilestoneMapper milestoneMapper,
            MainlineService mainlineService
    ) {
        this.thoughtMapper = thoughtMapper;
        this.noteMapper = noteMapper;
        this.learningMapper = learningMapper;
        this.milestoneMapper = milestoneMapper;
        this.mainlineService = mainlineService;
    }

    public record EvaluateInput(
            Integer desireScore,
            Integer valueScore,
            String effortLevel,
            String conflictLevel,
            LocalDate coolingUntil,
            String decisionOutcome,
            String dropReason,
            String goalStatement,
            String mvpAction,
            String stopLossRule
    ) {}

    public record PromoteResult(Thought thought, FocusTask task) {}

    public record ConvertNoteResult(Thought thought, KnowledgeNote note) {}

    public record IncubateMilestoneResult(Thought thought, Milestone milestone) {}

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
        thought.setDecisionOutcome("UNDECIDED");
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
        if (status == ThoughtStatus.DROPPED) {
            thought.setDecisionOutcome("DROPPED");
        } else if (status == ThoughtStatus.PARKED && "DROPPED".equals(thought.getDecisionOutcome())) {
            thought.setDecisionOutcome("UNDECIDED");
        }
        thought.setUpdatedAt(Instant.now());
        thoughtMapper.updateById(thought);
        return thought;
    }

    /**
     * V2.1：对想法进行四维评估、设置冷静期、记录放弃理由或填写 1 页孵化卡。
     */
    @Transactional
    public Thought evaluateThought(Long id, EvaluateInput in) {
        Thought thought = thoughtMapper.selectById(id);
        if (thought == null) {
            throw new ResourceNotFoundException("未找到该想法记录: " + id);
        }
        if (in.desireScore() != null) thought.setDesireScore(Math.clamp(in.desireScore(), 1, 5));
        if (in.valueScore() != null) thought.setValueScore(Math.clamp(in.valueScore(), 1, 5));
        thought.setEffortLevel(in.effortLevel() != null ? in.effortLevel().trim() : thought.getEffortLevel());
        thought.setConflictLevel(in.conflictLevel() != null ? in.conflictLevel().trim() : thought.getConflictLevel());
        thought.setCoolingUntil(in.coolingUntil());
        String outcome = (in.decisionOutcome() != null && !in.decisionOutcome().isBlank())
                ? in.decisionOutcome().trim()
                : "UNDECIDED";
        thought.setDecisionOutcome(outcome);
        thought.setDropReason(in.dropReason() != null ? in.dropReason().trim() : "");
        thought.setGoalStatement(in.goalStatement() != null ? in.goalStatement().trim() : "");
        thought.setMvpAction(in.mvpAction() != null ? in.mvpAction().trim() : "");
        thought.setStopLossRule(in.stopLossRule() != null ? in.stopLossRule().trim() : "");

        if ("DROPPED".equals(outcome)) {
            thought.setStatus(ThoughtStatus.DROPPED);
        } else if (thought.getStatus() == ThoughtStatus.DROPPED) {
            thought.setStatus(ThoughtStatus.PARKED);
        }
        thought.setUpdatedAt(Instant.now());
        thoughtMapper.updateById(thought);
        return thought;
    }

    /**
     * V2.1：将已孵化评估的想法一键立项为阶段里程碑，并将最小验证动作（MVP）自动建为首个步骤。
     */
    @Transactional
    public IncubateMilestoneResult incubateToMilestone(Long id) {
        Thought thought = thoughtMapper.selectById(id);
        if (thought == null) {
            throw new ResourceNotFoundException("未找到该想法记录: " + id);
        }
        long existingCount = milestoneMapper.selectCount(null);
        String code = "M" + (existingCount + 1);
        String title = (thought.getGoalStatement() != null && !thought.getGoalStatement().isBlank())
                ? thought.getGoalStatement().trim()
                : thought.getContent().trim();
        if (title.length() > 120) {
            title = title.substring(0, 117) + "...";
        }
        Milestone milestone = mainlineService.createMilestone(code, title, "孵化立项", (int) existingCount);

        String mvp = (thought.getMvpAction() != null && !thought.getMvpAction().isBlank())
                ? thought.getMvpAction().trim()
                : "完成 2 小时最小可行验证（MVP）";
        mainlineService.addStep(milestone.getId(), mvp);

        thought.setStatus(ThoughtStatus.PROMOTED);
        thought.setDecisionOutcome("INCUBATING");
        thought.setUpdatedAt(Instant.now());
        thoughtMapper.updateById(thought);
        return new IncubateMilestoneResult(thought, milestone);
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

    // ==================== 学习主题管理 (V2.1) ====================

    @Transactional(readOnly = true)
    public List<LearningTopic> listLearningTopics() {
        return learningMapper.selectList(
                Wrappers.<LearningTopic>lambdaQuery().orderByDesc(LearningTopic::getUpdatedAt)
        );
    }

    @Transactional
    public LearningTopic createLearningTopic(
            String title,
            String category,
            String status,
            Integer progressPercent,
            String resourceLink,
            String nextAction,
            String notes
    ) {
        Instant now = Instant.now();
        LearningTopic topic = new LearningTopic();
        topic.setTitle(title.trim());
        topic.setCategory(category != null && !category.isBlank() ? category.trim() : "技术");
        topic.setStatus(status != null && !status.isBlank() ? status.trim() : "LEARNING");
        topic.setProgressPercent(progressPercent != null ? Math.clamp(progressPercent, 0, 100) : 0);
        topic.setResourceLink(resourceLink != null ? resourceLink.trim() : "");
        topic.setNextAction(nextAction != null ? nextAction.trim() : "");
        topic.setNotes(notes != null ? notes.trim() : "");
        topic.setCreatedAt(now);
        topic.setUpdatedAt(now);
        learningMapper.insert(topic);
        return topic;
    }

    @Transactional
    public LearningTopic updateLearningTopic(
            Long id,
            String title,
            String category,
            String status,
            Integer progressPercent,
            String resourceLink,
            String nextAction,
            String notes
    ) {
        LearningTopic topic = learningMapper.selectById(id);
        if (topic == null) {
            throw new ResourceNotFoundException("未找到学习主题: " + id);
        }
        if (title != null && !title.isBlank()) topic.setTitle(title.trim());
        if (category != null && !category.isBlank()) topic.setCategory(category.trim());
        if (status != null && !status.isBlank()) topic.setStatus(status.trim());
        if (progressPercent != null) topic.setProgressPercent(Math.clamp(progressPercent, 0, 100));
        if (resourceLink != null) topic.setResourceLink(resourceLink.trim());
        if (nextAction != null) topic.setNextAction(nextAction.trim());
        if (notes != null) topic.setNotes(notes.trim());
        topic.setUpdatedAt(Instant.now());
        learningMapper.updateById(topic);
        return topic;
    }

    @Transactional
    public void deleteLearningTopic(Long id) {
        if (learningMapper.deleteById(id) == 0) {
            throw new ResourceNotFoundException("未找到学习主题: " + id);
        }
    }
}
