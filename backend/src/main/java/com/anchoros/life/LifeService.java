package com.anchoros.life;

import com.anchoros.common.ResourceNotFoundException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class LifeService {

    private final HabitMapper habitMapper;
    private final HabitCheckinMapper checkinMapper;

    public LifeService(HabitMapper habitMapper, HabitCheckinMapper checkinMapper) {
        this.habitMapper = habitMapper;
        this.checkinMapper = checkinMapper;
    }

    public record HabitRow(
            Long id,
            String name,
            String tag,
            List<Boolean> days,
            int currentStreak,
            int longestStreak,
            int totalCheckins
    ) {}

    public record HabitMatrix(
            List<LocalDate> dates,
            List<HabitRow> habits
    ) {}

    @Transactional(readOnly = true)
    public HabitMatrix getRecentMatrix(int windowDays) {
        int span = Math.clamp(windowDays, 1, 30);
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(span - 1L);

        List<LocalDate> dates = new ArrayList<>(span);
        for (int i = 0; i < span; i++) {
            dates.add(start.plusDays(i));
        }

        List<Habit> habits = habitMapper.selectList(
                Wrappers.<Habit>lambdaQuery()
                        .orderByAsc(Habit::getSortOrder)
                        .orderByAsc(Habit::getId)
        );
        // 拉取全量打卡日期用于计算当前连续、最长连续与累计打卡次数
        Map<Long, Set<LocalDate>> allCheckMap = checkinMapper.selectList(null)
                .stream()
                .collect(Collectors.groupingBy(
                        HabitCheckin::getHabitId,
                        Collectors.mapping(HabitCheckin::getCheckinDate, Collectors.toSet())
                ));

        List<HabitRow> rows = habits.stream()
                .map(h -> {
                    Set<LocalDate> doneSet = allCheckMap.getOrDefault(h.getId(), Set.of());
                    List<Boolean> flags = dates.stream().map(doneSet::contains).toList();
                    int currentStreak = computeCurrentStreak(doneSet, today);
                    int longestStreak = computeLongestStreak(doneSet);
                    return new HabitRow(
                            h.getId(), h.getName(), h.getTag(), flags,
                            currentStreak, longestStreak, doneSet.size()
                    );
                })
                .toList();

        return new HabitMatrix(dates, rows);
    }

    private static int computeCurrentStreak(Set<LocalDate> doneSet, LocalDate today) {
        if (doneSet.isEmpty()) return 0;
        LocalDate cursor = doneSet.contains(today) ? today : today.minusDays(1);
        int streak = 0;
        while (doneSet.contains(cursor)) {
            streak++;
            cursor = cursor.minusDays(1);
        }
        return streak;
    }

    private static int computeLongestStreak(Set<LocalDate> doneSet) {
        if (doneSet.isEmpty()) return 0;
        List<LocalDate> sorted = doneSet.stream().sorted().toList();
        int longest = 1;
        int cur = 1;
        for (int i = 1; i < sorted.size(); i++) {
            if (sorted.get(i - 1).plusDays(1).equals(sorted.get(i))) {
                cur++;
                if (cur > longest) longest = cur;
            } else {
                cur = 1;
            }
        }
        return longest;
    }

    @Transactional
    public Habit createHabit(String name, String tag, boolean checkToday) {
        long existingCount = habitMapper.selectCount(null);
        Habit habit = new Habit();
        habit.setName(name.trim());
        habit.setTag(tag != null && !tag.isBlank() ? tag.trim() : "习惯");
        habit.setSortOrder((int) existingCount);
        habit.setCreatedAt(Instant.now());
        habitMapper.insert(habit);
        if (checkToday) {
            toggleCheckin(habit.getId(), LocalDate.now());
        }
        return habit;
    }

    @Transactional
    public boolean toggleCheckin(Long habitId, LocalDate date) {
        if (habitMapper.selectById(habitId) == null) {
            throw new ResourceNotFoundException("未找到习惯项: " + habitId);
        }
        LocalDate target = date != null ? date : LocalDate.now();
        HabitCheckin existing = checkinMapper.selectOne(
                Wrappers.<HabitCheckin>lambdaQuery()
                        .eq(HabitCheckin::getHabitId, habitId)
                        .eq(HabitCheckin::getCheckinDate, target)
        );
        if (existing != null) {
            checkinMapper.deleteById(existing.getId());
            return false;
        }
        HabitCheckin checkin = new HabitCheckin();
        checkin.setHabitId(habitId);
        checkin.setCheckinDate(target);
        checkin.setCreatedAt(Instant.now());
        checkinMapper.insert(checkin);
        return true;
    }

    @Transactional
    public void deleteHabit(Long habitId) {
        if (habitMapper.selectById(habitId) == null) {
            throw new ResourceNotFoundException("未找到习惯项: " + habitId);
        }
        checkinMapper.delete(
                Wrappers.<HabitCheckin>lambdaQuery().eq(HabitCheckin::getHabitId, habitId)
        );
        habitMapper.deleteById(habitId);
    }
}
