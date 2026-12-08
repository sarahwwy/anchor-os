package com.anchoros.mainline;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface MainlineGoalRepository extends JpaRepository<MainlineGoal, Long> {
    Optional<MainlineGoal> findFirstByActiveTrueOrderByUpdatedAtDesc();
}
