package com.anchoros.review;

import com.anchoros.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    public record SaveReviewRequest(
            LocalDate reviewDate,
            @Min(value = 1, message = "精力状态最低为 1")
            @Max(value = 5, message = "精力状态最高为 5")
            int energyLevel,
            @Size(max = 1000, message = "推进记录不能超过 1000 字")
            String progressNote,
            @Size(max = 1000, message = "岔路记录不能超过 1000 字")
            String distractionNote
    ) {}

    @GetMapping
    public ApiResponse<List<DailyReview>> listRecent() {
        return ApiResponse.ok(reviewService.listRecent());
    }

    @GetMapping("/trend")
    public ApiResponse<List<ReviewService.TrendPoint>> getTrend(@RequestParam(defaultValue = "14") int days) {
        return ApiResponse.ok(reviewService.getTrend(days));
    }

    @GetMapping("/by-date")
    public ApiResponse<DailyReview> getByDate(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date
    ) {
        return ApiResponse.ok(reviewService.findByDate(date).orElse(null));
    }

    @PutMapping
    public ApiResponse<DailyReview> saveReview(@Valid @RequestBody SaveReviewRequest request) {
        return ApiResponse.ok(reviewService.saveOrUpdate(
                request.reviewDate(),
                request.energyLevel(),
                request.progressNote(),
                request.distractionNote()
        ));
    }
}
