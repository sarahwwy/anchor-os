package com.anchoros.inbox;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface KnowledgeNoteRepository extends JpaRepository<KnowledgeNote, Long> {
    List<KnowledgeNote> findAllByOrderByUpdatedAtDesc();
}
