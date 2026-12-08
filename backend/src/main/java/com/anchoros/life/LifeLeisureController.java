package com.anchoros.life;

import com.anchoros.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/life")
public class LifeLeisureController {

    private final LifeLeisureService leisureService;

    public LifeLeisureController(LifeLeisureService leisureService) {
        this.leisureService = leisureService;
    }

    public record SaveMediaRequest(
            @Size(max = 16) String mediaType,
            @NotBlank(message = "作品名称不能为空") @Size(max = 160) String title,
            @Size(max = 120) String creator,
            @Size(max = 16) String status,
            Integer rating,
            @Size(max = 200) String tags,
            LocalDate finishDate,
            @Size(max = 500) String coverUrl,
            @Size(max = 1500) String comment
    ) {}

    public record SaveTripRequest(
            @NotBlank(message = "目的地不能为空") @Size(max = 120) String destination,
            @Size(max = 16) String status,
            LocalDate startDate,
            LocalDate endDate,
            Double budgetAmount,
            Double actualAmount,
            @Size(max = 120) String companions,
            @Size(max = 1500) String checklist,
            @Size(max = 1500) String highlights,
            @Size(max = 2000) String photoUrls
    ) {}

    @GetMapping("/media")
    public ApiResponse<List<MediaItem>> listMedia(
            @RequestParam(required = false) String mediaType,
            @RequestParam(required = false) String status
    ) {
        return ApiResponse.ok(leisureService.listMedia(mediaType, status));
    }

    @PostMapping("/media")
    public ApiResponse<MediaItem> createMedia(@Valid @RequestBody SaveMediaRequest req) {
        return ApiResponse.ok(leisureService.createMedia(
                req.mediaType(), req.title(), req.creator(), req.status(),
                req.rating(), req.tags(), req.finishDate(), req.coverUrl(), req.comment()
        ));
    }

    @PutMapping("/media/{id}")
    public ApiResponse<MediaItem> updateMedia(@PathVariable Long id, @Valid @RequestBody SaveMediaRequest req) {
        return ApiResponse.ok(leisureService.updateMedia(
                id, req.mediaType(), req.title(), req.creator(), req.status(),
                req.rating(), req.tags(), req.finishDate(), req.coverUrl(), req.comment()
        ));
    }

    @DeleteMapping("/media/{id}")
    public ApiResponse<Void> deleteMedia(@PathVariable Long id) {
        leisureService.deleteMedia(id);
        return ApiResponse.ok();
    }

    @GetMapping("/trips")
    public ApiResponse<List<TravelTrip>> listTrips(@RequestParam(required = false) String status) {
        return ApiResponse.ok(leisureService.listTrips(status));
    }

    @PostMapping("/trips")
    public ApiResponse<TravelTrip> createTrip(@Valid @RequestBody SaveTripRequest req) {
        return ApiResponse.ok(leisureService.createTrip(
                req.destination(), req.status(), req.startDate(), req.endDate(),
                req.budgetAmount(), req.actualAmount(), req.companions(),
                req.checklist(), req.highlights(), req.photoUrls()
        ));
    }

    @PutMapping("/trips/{id}")
    public ApiResponse<TravelTrip> updateTrip(@PathVariable Long id, @Valid @RequestBody SaveTripRequest req) {
        return ApiResponse.ok(leisureService.updateTrip(
                id, req.destination(), req.status(), req.startDate(), req.endDate(),
                req.budgetAmount(), req.actualAmount(), req.companions(),
                req.checklist(), req.highlights(), req.photoUrls()
        ));
    }

    @DeleteMapping("/trips/{id}")
    public ApiResponse<Void> deleteTrip(@PathVariable Long id) {
        leisureService.deleteTrip(id);
        return ApiResponse.ok();
    }
}
