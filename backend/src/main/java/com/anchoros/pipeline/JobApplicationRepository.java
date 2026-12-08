package com.anchoros.pipeline;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface JobApplicationRepository extends JpaRepository<JobApplication, Long> {
    List<JobApplication> findAllByOrderByUpdatedAtDesc();

    long countByStage(JobStage stage);
}
