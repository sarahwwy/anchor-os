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
public class FocusSessionService {

    private final FocusSessionMapper sessionMapper;
    private final MainlineService mainlineService;

    public FocusSessionService(FocusSessionMapper sessionMapper, MainlineService mainlineService) {
        this.sessionMapper = sessionMapper;
        this.mainlineService = mainlineService;
    }

    public record CreateSessionRequest(
            Long taskId,
            String taskLabel,
            String category,
            Integer plannedMinutes,
            Integer actualMinutes,
            Boolean completed,
            LocalDate sessionDate,
            String note
    ) {}

    public record DailyStat(LocalDate date, int minutes, int count) {}
    public record CategoryStat(String category, int minutes, int percent) {}
    public record LabelStat(String label, int minutes, int percent) {}

    public record FocusStatsResponse(
            String range,
            int totalMinutes,
            int completedCount,
            int totalCount,
            int completionRate,
            List<DailyStat> dailyStats,
            List<CategoryStat> categoryStats,
            List<LabelStat> labelStats,
            List<FocusSession> sessions
    ) {}

    @Transactional
    public FocusSession createSession(CreateSessionRequest req) {
        if (req == null) {
            throw new IllegalArgumentException("专注记录不能为空");
        }
        String label = req.taskLabel() != null && !req.taskLabel().isBlank()
                ? req.taskLabel().trim() : "自由专注";
        if (label.length() > 120) {
            label = label.substring(0, 120);
        }
        String category = req.category() != null && !req.category().isBlank()
                ? req.category().trim() : "工作";
        int planned = req.plannedMinutes() != null ? Math.clamp(req.plannedMinutes(), 1, 240) : 25;
        int actual = req.actualMinutes() != null ? Math.clamp(req.actualMinutes(), 1, 240) : planned;
        boolean completed = req.completed() == null || req.completed();

        FocusSession s = new FocusSession();
        s.setUserId(UserContext.currentUserId());
        s.setTaskId(req.taskId());
        s.setTaskLabel(label);
        s.setCategory(category);
        s.setPlannedMinutes(planned);
        s.setActualMinutes(actual);
        s.setCompleted(completed);
        s.setSessionDate(req.sessionDate() != null ? req.sessionDate() : LocalDate.now());
        s.setNote(req.note() != null ? req.note().trim() : "");
        s.setCreatedAt(Instant.now());
        sessionMapper.insert(s);

        if (completed && req.taskId() != null) {
            try {
                mainlineService.incrementPomodoro(req.taskId());
            } catch (ResourceNotFoundException ignored) {
                // Task may have been removed; keep focus log intact
            }
        }
        return s;
    }

    @Transactional
    public void deleteSession(Long id) {
        Long uid = UserContext.currentUserId();
        FocusSession s = sessionMapper.selectById(id);
        if (s == null || !uid.equals(s.getUserId())) {
            throw new ResourceNotFoundException("未找到专注记录: " + id);
        }
        sessionMapper.deleteById(id);
    }

    @Transactional(readOnly = true)
    public FocusStatsResponse getStats(String rangeParam) {
        Long uid = UserContext.currentUserId();
        String range = (rangeParam == null || rangeParam.isBlank()) ? "week" : rangeParam.toLowerCase(Locale.ROOT);
        LocalDate today = LocalDate.now();
        LocalDate from = switch (range) {
            case "month" -> today.minusDays(29);
            case "all" -> null;
            default -> {
                range = "week";
                yield today.minusDays(6);
            }
        };

        LambdaQueryWrapper<FocusSession> q = new LambdaQueryWrapper<FocusSession>()
                .eq(FocusSession::getUserId, uid)
                .orderByDesc(FocusSession::getSessionDate)
                .orderByDesc(FocusSession::getId);
        if (from != null) {
            q.ge(FocusSession::getSessionDate, from).le(FocusSession::getSessionDate, today);
        }
        List<FocusSession> sessions = sessionMapper.selectList(q);

        int totalMinutes = 0;
        int completedCount = 0;
        Map<LocalDate, int[]> dailyMap = new TreeMap<>();
        if (from != null) {
            for (LocalDate d = from; !d.isAfter(today); d = d.plusDays(1)) {
                dailyMap.put(d, new int[]{0, 0});
            }
        }
        Map<String, Integer> catMinutes = new LinkedHashMap<>();
        Map<String, Integer> labelMinutes = new LinkedHashMap<>();

        for (FocusSession s : sessions) {
            int mins = Math.max(0, s.getActualMinutes());
            totalMinutes += mins;
            if (s.isCompleted()) {
                completedCount++;
            }
            if (s.getSessionDate() != null) {
                int[] agg = dailyMap.computeIfAbsent(s.getSessionDate(), k -> new int[]{0, 0});
                agg[0] += mins;
                agg[1] += 1;
            }
            String cat = (s.getCategory() == null || s.getCategory().isBlank()) ? "工作" : s.getCategory();
            catMinutes.merge(cat, mins, Integer::sum);
            String lbl = (s.getTaskLabel() == null || s.getTaskLabel().isBlank()) ? "自由专注" : s.getTaskLabel();
            labelMinutes.merge(lbl, mins, Integer::sum);
        }

        int totalCount = sessions.size();
        int completionRate = totalCount == 0 ? 0 : (int) Math.round((completedCount * 100.0) / totalCount);

        List<DailyStat> dailyStats = dailyMap.entrySet().stream()
                .map(e -> new DailyStat(e.getKey(), e.getValue()[0], e.getValue()[1]))
                .toList();

        int denom = Math.max(1, totalMinutes);
        List<CategoryStat> categoryStats = catMinutes.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .map(e -> new CategoryStat(e.getKey(), e.getValue(), (int) Math.round((e.getValue() * 100.0) / denom)))
                .toList();

        List<LabelStat> labelStats = labelMinutes.entrySet().stream()
                .sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .limit(8)
                .map(e -> new LabelStat(e.getKey(), e.getValue(), (int) Math.round((e.getValue() * 100.0) / denom)))
                .toList();

        return new FocusStatsResponse(
                range, totalMinutes, completedCount, totalCount, completionRate,
                dailyStats, categoryStats, labelStats, sessions.stream().limit(30).toList()
        );
    }
}
