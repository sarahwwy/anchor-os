package com.anchoros.inbox;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ThoughtRepository extends JpaRepository<Thought, Long> {
    List<Thought> findAllByOrderByCreatedAtDesc();

    List<Thought> findByStatusOrderByCreatedAtDesc(ThoughtStatus status);

    List<Thought> findByCategoryOrderByCreatedAtDesc(ThoughtCategory category);

    List<Thought> findByStatusAndCategoryOrderByCreatedAtDesc(ThoughtStatus status, ThoughtCategory category);

    long countByStatus(ThoughtStatus status);
}
