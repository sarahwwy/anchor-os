package com.anchoros.mainline;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface MilestoneStepRepository extends JpaRepository<MilestoneStep, Long> {
    List<MilestoneStep> findAllByOrderBySortOrderAscIdAsc();

    List<MilestoneStep> findByMilestoneIdOrderBySortOrderAscIdAsc(Long milestoneId);

    long countByDoneTrue();
}
