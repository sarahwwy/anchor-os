package com.anchoros.life;

import com.anchoros.common.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class LifeService {

    private final HabitRepository habitRepository;
    private final HabitCheckinRepository checkinRepository;

    public LifeService(HabitRepository habitRepository, HabitCheckinRepository checkinRepository) {
        this.habitRepository = habitRepository;
        this.checkinRepository = checkinRepository;
    }

    public record HabitRow(
            Long id,
            String name,
            String tag,
            List<Boolean> days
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

        List<Habit> habits = habitRepository.findAllByOrderBySortOrderAscIdAsc();
        Map<Long, Set<LocalDate>> checkMap = checkinRepository.findByCheckinDateBetween(start, today)
                .stream()
                .collect(Collectors.groupingBy(
                        HabitCheckin::getHabitId,
                        Collectors.mapping(HabitCheckin::getCheckinDate, Collectors.toSet())
                ));

        List<HabitRow> rows = habits.stream()
                .map(h -> {
                    Set<LocalDate> doneSet = checkMap.getOrDefault(h.getId(), Set.of());
                    List<Boolean> flags = dates.stream().map(doneSet::contains).toList();
                    return new HabitRow(h.getId(), h.getName(), h.getTag(), flags);
                })
                .toList();

        return new HabitMatrix(dates, rows);
    }

    @Transactional
    public Habit createHabit(String name, String tag, boolean checkToday) {
        List<Habit> existing = habitRepository.findAllByOrderBySortOrderAscIdAsc();
        Habit habit = new Habit();
        habit.setName(name.trim());
        habit.setTag(tag != null && !tag.isBlank() ? tag.trim() : "习惯");
        habit.setSortOrder(existing.size());
        Habit saved = habitRepository.save(habit);
        if (checkToday) {
            toggleCheckin(saved.getId(), LocalDate.now());
        }
        return saved;
    }

    @Transactional
    public boolean toggleCheckin(Long habitId, LocalDate date) {
        if (!habitRepository.existsById(habitId)) {
            throw new ResourceNotFoundException("未找到习惯项: " + habitId);
        }
        LocalDate target = date != null ? date : LocalDate.now();
        Optional<HabitCheckin> existing = checkinRepository.findByHabitIdAndCheckinDate(habitId, target);
        if (existing.isPresent()) {
            checkinRepository.delete(existing.get());
            return false;
        }
        HabitCheckin checkin = new HabitCheckin();
        checkin.setHabitId(habitId);
        checkin.setCheckinDate(target);
        checkinRepository.save(checkin);
        return true;
    }

    @Transactional
    public void deleteHabit(Long habitId) {
        if (!habitRepository.existsById(habitId)) {
            throw new ResourceNotFoundException("未找到习惯项: " + habitId);
        }
        checkinRepository.deleteByHabitId(habitId);
        habitRepository.deleteById(habitId);
    }
}
