package com.anchoros.pipeline;

import com.anchoros.common.ApiResponse;
import com.anchoros.mainline.FocusTask;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/pipeline/jobs")
public class PipelineController {

    private final PipelineService pipelineService;

    public PipelineController(PipelineService pipelineService) {
        this.pipelineService = pipelineService;
    }

    public record SaveJobRequest(
            @NotBlank(message = "公司名称不能为空")
            @Size(max = 100)
            String company,
            @NotBlank(message = "岗位名称不能为空")
            @Size(max = 100)
            String role,
            JobStage stage,
            @Min(1) @Max(100)
            Integer matchScore,
            @Size(max = 60)
            String salary,
            @Size(max = 200)
            String nextStep,
            @Size(max = 2000)
            String notes
    ) {}

    public record UpdateStageRequest(
            @NotNull(message = "阶段不能为空")
            JobStage stage
    ) {}

    @GetMapping
    public ApiResponse<List<JobApplication>> list() {
        return ApiResponse.ok(pipelineService.listAll());
    }

    @PostMapping
    public ApiResponse<JobApplication> create(@Valid @RequestBody SaveJobRequest req) {
        return ApiResponse.ok(pipelineService.create(
                req.company(), req.role(), req.stage(), req.matchScore(), req.salary(), req.nextStep(), req.notes()
        ));
    }

    @PutMapping("/{id}")
    public ApiResponse<JobApplication> update(@PathVariable Long id, @Valid @RequestBody SaveJobRequest req) {
        return ApiResponse.ok(pipelineService.update(
                id, req.company(), req.role(), req.stage(), req.matchScore(), req.salary(), req.nextStep(), req.notes()
        ));
    }

    @PatchMapping("/{id}/stage")
    public ApiResponse<JobApplication> updateStage(@PathVariable Long id, @Valid @RequestBody UpdateStageRequest req) {
        return ApiResponse.ok(pipelineService.updateStage(id, req.stage()));
    }

    @PostMapping("/{id}/push-today")
    public ApiResponse<FocusTask> pushToday(@PathVariable Long id) {
        return ApiResponse.ok(pipelineService.pushNextStepToToday(id));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        pipelineService.delete(id);
        return ApiResponse.ok();
    }
}
