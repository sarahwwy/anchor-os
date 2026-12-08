package com.anchoros.life;

import com.anchoros.common.ResourceNotFoundException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * 书影音馆与旅行计划/足迹服务。
 */
@Service
public class LifeLeisureService {

    private static final Set<String> MEDIA_TYPES = Set.of("BOOK", "MOVIE", "SERIES", "PODCAST");
    private static final Set<String> MEDIA_STATUS = Set.of("WISH", "DOING", "DONE");
    private static final Set<String> TRIP_STATUS = Set.of("WISH", "PLANNED", "DONE");

    private final MediaItemMapper mediaMapper;
    private final TravelTripMapper tripMapper;

    public LifeLeisureService(MediaItemMapper mediaMapper, TravelTripMapper tripMapper) {
        this.mediaMapper = mediaMapper;
        this.tripMapper = tripMapper;
    }

    // ==================== Media Library ====================

    public List<MediaItem> listMedia(String mediaType, String status) {
        LambdaQueryWrapper<MediaItem> q = new LambdaQueryWrapper<>();
        if (mediaType != null && !mediaType.isBlank()) {
            q.eq(MediaItem::getMediaType, mediaType.trim().toUpperCase());
        }
        if (status != null && !status.isBlank()) {
            q.eq(MediaItem::getStatus, status.trim().toUpperCase());
        }
        q.orderByDesc(MediaItem::getUpdatedAt).orderByDesc(MediaItem::getId);
        return mediaMapper.selectList(q);
    }

    @Transactional
    public MediaItem createMedia(
            String mediaType,
            String title,
            String creator,
            String status,
            Integer rating,
            String tags,
            LocalDate finishDate,
            String coverUrl,
            String comment
    ) {
        MediaItem item = new MediaItem();
        applyMediaFields(item, mediaType, title, creator, status, rating, tags, finishDate, coverUrl, comment);
        Instant now = Instant.now();
        item.setCreatedAt(now);
        item.setUpdatedAt(now);
        mediaMapper.insert(item);
        return item;
    }

    @Transactional
    public MediaItem updateMedia(
            Long id,
            String mediaType,
            String title,
            String creator,
            String status,
            Integer rating,
            String tags,
            LocalDate finishDate,
            String coverUrl,
            String comment
    ) {
        MediaItem item = mediaMapper.selectById(id);
        if (item == null) {
            throw new ResourceNotFoundException("书影音条目不存在: " + id);
        }
        applyMediaFields(item, mediaType, title, creator, status, rating, tags, finishDate, coverUrl, comment);
        item.setUpdatedAt(Instant.now());
        mediaMapper.updateById(item);
        return item;
    }

    @Transactional
    public void deleteMedia(Long id) {
        if (mediaMapper.selectById(id) == null) {
            throw new ResourceNotFoundException("书影音条目不存在: " + id);
        }
        mediaMapper.deleteById(id);
    }

    private void applyMediaFields(
            MediaItem item,
            String mediaType,
            String title,
            String creator,
            String status,
            Integer rating,
            String tags,
            LocalDate finishDate,
            String coverUrl,
            String comment
    ) {
        String normType = mediaType != null ? mediaType.trim().toUpperCase() : "BOOK";
        String normStatus = status != null ? status.trim().toUpperCase() : "WISH";
        item.setMediaType(MEDIA_TYPES.contains(normType) ? normType : "BOOK");
        item.setTitle(title.trim());
        item.setCreator(trimOrNull(creator));
        item.setStatus(MEDIA_STATUS.contains(normStatus) ? normStatus : "WISH");
        int normRating = rating != null ? Math.max(0, Math.min(5, rating)) : 0;
        item.setRating(normRating);
        item.setTags(trimOrNull(tags));
        if ("DONE".equals(item.getStatus()) && finishDate == null) {
            item.setFinishDate(LocalDate.now());
        } else {
            item.setFinishDate(finishDate);
        }
        item.setCoverUrl(trimOrNull(coverUrl));
        item.setComment(trimOrNull(comment));
    }

    // ==================== Travel Trips ====================

    public List<TravelTrip> listTrips(String status) {
        LambdaQueryWrapper<TravelTrip> q = new LambdaQueryWrapper<>();
        if (status != null && !status.isBlank()) {
            q.eq(TravelTrip::getStatus, status.trim().toUpperCase());
        }
        q.orderByDesc(TravelTrip::getStartDate).orderByDesc(TravelTrip::getUpdatedAt).orderByDesc(TravelTrip::getId);
        return tripMapper.selectList(q);
    }

    @Transactional
    public TravelTrip createTrip(
            String destination,
            String status,
            LocalDate startDate,
            LocalDate endDate,
            Double budgetAmount,
            Double actualAmount,
            String companions,
            String checklist,
            String highlights,
            String photoUrls
    ) {
        TravelTrip trip = new TravelTrip();
        applyTripFields(trip, destination, status, startDate, endDate, budgetAmount, actualAmount, companions, checklist, highlights, photoUrls);
        Instant now = Instant.now();
        trip.setCreatedAt(now);
        trip.setUpdatedAt(now);
        tripMapper.insert(trip);
        return trip;
    }

    @Transactional
    public TravelTrip updateTrip(
            Long id,
            String destination,
            String status,
            LocalDate startDate,
            LocalDate endDate,
            Double budgetAmount,
            Double actualAmount,
            String companions,
            String checklist,
            String highlights,
            String photoUrls
    ) {
        TravelTrip trip = tripMapper.selectById(id);
        if (trip == null) {
            throw new ResourceNotFoundException("旅行记录不存在: " + id);
        }
        applyTripFields(trip, destination, status, startDate, endDate, budgetAmount, actualAmount, companions, checklist, highlights, photoUrls);
        trip.setUpdatedAt(Instant.now());
        tripMapper.updateById(trip);
        return trip;
    }

    @Transactional
    public void deleteTrip(Long id) {
        if (tripMapper.selectById(id) == null) {
            throw new ResourceNotFoundException("旅行记录不存在: " + id);
        }
        tripMapper.deleteById(id);
    }

    private void applyTripFields(
            TravelTrip trip,
            String destination,
            String status,
            LocalDate startDate,
            LocalDate endDate,
            Double budgetAmount,
            Double actualAmount,
            String companions,
            String checklist,
            String highlights,
            String photoUrls
    ) {
        String normStatus = status != null ? status.trim().toUpperCase() : "WISH";
        trip.setDestination(destination.trim());
        trip.setStatus(TRIP_STATUS.contains(normStatus) ? normStatus : "WISH");
        trip.setStartDate(startDate);
        trip.setEndDate(endDate);
        trip.setBudgetAmount(budgetAmount);
        trip.setActualAmount(actualAmount);
        trip.setCompanions(trimOrNull(companions));
        trip.setChecklist(trimOrNull(checklist));
        trip.setHighlights(trimOrNull(highlights));
        trip.setPhotoUrls(trimOrNull(photoUrls));
    }

    private String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
