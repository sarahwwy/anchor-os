package com.anchoros.mainline;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface FocusTaskRepository extends JpaRepository<FocusTask, Long> {
    List<FocusTask> findByFocusDateOrderByStatusAscCreatedAtAsc(LocalDate focusDate);

    List<FocusTask> findByFocusDateBetweenAndStatus(LocalDate start, LocalDate end, TaskStatus status);

    long countByFocusDateAndStatus(LocalDate focusDate, TaskStatus status);

    long countByFocusDate(LocalDate focusDate);
}
