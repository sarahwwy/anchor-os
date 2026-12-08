package com.anchoros.pipeline;

import com.anchoros.common.ResourceNotFoundException;
import com.anchoros.mainline.FocusTask;
import com.anchoros.mainline.MainlineService;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
public class PipelineService {

    private final JobApplicationMapper jobMapper;
    private final MainlineService mainlineService;

    public PipelineService(JobApplicationMapper jobMapper, MainlineService mainlineService) {
        this.jobMapper = jobMapper;
        this.mainlineService = mainlineService;
    }

    @Transactional(readOnly = true)
    public List<JobApplication> listAll() {
        return jobMapper.selectList(
                Wrappers.<JobApplication>lambdaQuery().orderByDesc(JobApplication::getUpdatedAt)
        );
    }

    @Transactional
    public JobApplication create(
            String company,
            String role,
            JobStage stage,
            Integer matchScore,
            String salary,
            String nextStep,
            String notes
    ) {
        Instant now = Instant.now();
        JobApplication job = new JobApplication();
        job.setCompany(company.trim());
        job.setRole(role.trim());
        job.setStage(stage != null ? stage : JobStage.APPLIED);
        job.setMatchScore(matchScore != null ? Math.clamp(matchScore, 1, 100) : 85);
        job.setSalary(salary != null && !salary.isBlank() ? salary.trim() : "面议");
        job.setNextStep(nextStep != null ? nextStep.trim() : "跟进进度");
        job.setNotes(notes != null ? notes.trim() : "");
        job.setCreatedAt(now);
        job.setUpdatedAt(now);
        jobMapper.insert(job);
        return job;
    }

    @Transactional
    public JobApplication update(
            Long id,
            String company,
            String role,
            JobStage stage,
            Integer matchScore,
            String salary,
            String nextStep,
            String notes
    ) {
        JobApplication job = jobMapper.selectById(id);
        if (job == null) {
            throw new ResourceNotFoundException("未找到投递记录: " + id);
        }
        if (company != null && !company.isBlank()) job.setCompany(company.trim());
        if (role != null && !role.isBlank()) job.setRole(role.trim());
        if (stage != null) job.setStage(stage);
        if (matchScore != null) job.setMatchScore(Math.clamp(matchScore, 1, 100));
        if (salary != null) job.setSalary(salary.isBlank() ? "面议" : salary.trim());
        if (nextStep != null) job.setNextStep(nextStep.trim());
        if (notes != null) job.setNotes(notes.trim());
        job.setUpdatedAt(Instant.now());
        jobMapper.updateById(job);
        return job;
    }

    @Transactional
    public JobApplication updateStage(Long id, JobStage stage) {
        JobApplication job = jobMapper.selectById(id);
        if (job == null) {
            throw new ResourceNotFoundException("未找到投递记录: " + id);
        }
        job.setStage(stage);
        job.setUpdatedAt(Instant.now());
        jobMapper.updateById(job);
        return job;
    }

    @Transactional
    public FocusTask pushNextStepToToday(Long id) {
        JobApplication job = jobMapper.selectById(id);
        if (job == null) {
            throw new ResourceNotFoundException("未找到投递记录: " + id);
        }
        String action = (job.getNextStep() != null && !job.getNextStep().isBlank())
                ? job.getNextStep()
                : "跟进岗位进度";
        return mainlineService.createTask(
                "[" + job.getCompany() + "] " + action,
                job.getRole(),
                LocalDate.now(),
                null,
                "求职看板",
                1
        );
    }

    @Transactional
    public void delete(Long id) {
        if (jobMapper.deleteById(id) == 0) {
            throw new ResourceNotFoundException("未找到投递记录: " + id);
        }
    }
}
