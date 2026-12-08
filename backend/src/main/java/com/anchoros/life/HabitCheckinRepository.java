package com.anchoros.life;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface HabitCheckinRepository extends JpaRepository<HabitCheckin, Long> {
    List<HabitCheckin> findByCheckinDateBetween(LocalDate start, LocalDate end);

    Optional<HabitCheckin> findByHabitIdAndCheckinDate(Long habitId, LocalDate checkinDate);

    long countByCheckinDate(LocalDate checkinDate);

    void deleteByHabitId(Long habitId);
}
