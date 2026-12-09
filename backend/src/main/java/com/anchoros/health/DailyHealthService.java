package com.anchoros.health;

import com.anchoros.auth.UserContext;
import com.anchoros.common.ResourceNotFoundException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.*;

@Service
public class DailyHealthService {

    private final DailyHealthLogMapper logMapper;
    private final HealthStandardMapper standardMapper;

    public DailyHealthService(DailyHealthLogMapper logMapper, HealthStandardMapper standardMapper) {
        this.logMapper = logMapper;
        this.standardMapper = standardMapper;
    }

    public record UpsertDailyHealthRequest(
            LocalDate logDate,
            Integer steps,
            Double sleepHours,
            Integer sleepQuality,
            Integer waterMl,
            Double weightKg,
            String dietNote,
            String dietImages
    ) {}

    public record UpdateStandardRequest(Double targetValue) {}

    public record DailyHealthOverview(
            DailyHealthLog todayLog,
            List<DailyHealthLog> logs,
            List<HealthStandard> standards,
            int avgSteps,
            double avgSleep,
            int avgWater,
            Double latestWeight
    ) {}

    @Transactional
    public DailyHealthOverview getOverview(int daysParam) {
        Long uid = UserContext.currentUserId();
        ensureDefaultStandards(uid);
        int days = Math.clamp(daysParam, 1, 90);
        LocalDate today = LocalDate.now();
        LocalDate from = today.minusDays(days - 1L);

        List<DailyHealthLog> logs = logMapper.selectList(
                new LambdaQueryWrapper<DailyHealthLog>()
                        .eq(DailyHealthLog::getUserId, uid)
                        .ge(DailyHealthLog::getLogDate, from)
                        .le(DailyHealthLog::getLogDate, today)
                        .orderByAsc(DailyHealthLog::getLogDate)
        );
        DailyHealthLog todayLog = logs.stream()
                .filter(l -> today.equals(l.getLogDate()))
                .findFirst()
                .orElse(null);

        List<Integer> stepVals = logs.stream().map(DailyHealthLog::getSteps).filter(Objects::nonNull).toList();
        List<Double> sleepVals = logs.stream().map(DailyHealthLog::getSleepHours).filter(Objects::nonNull).toList();
        List<Integer> waterVals = logs.stream().map(DailyHealthLog::getWaterMl).filter(Objects::nonNull).toList();

        int avgSteps = stepVals.isEmpty() ? 0 : (int) Math.round(stepVals.stream().mapToInt(Integer::intValue).average().orElse(0));
        double avgSleep = sleepVals.isEmpty() ? 0.0 : Math.round(sleepVals.stream().mapToDouble(Double::doubleValue).average().orElse(0) * 10.0) / 10.0;
        int avgWater = waterVals.isEmpty() ? 0 : (int) Math.round(waterVals.stream().mapToInt(Integer::intValue).average().orElse(0));

        DailyHealthLog latestWeightRow = logMapper.selectOne(
                new LambdaQueryWrapper<DailyHealthLog>()
                        .eq(DailyHealthLog::getUserId, uid)
                        .isNotNull(DailyHealthLog::getWeightKg)
                        .orderByDesc(DailyHealthLog::getLogDate)
                        .last("LIMIT 1")
        );
        Double latestWeight = latestWeightRow != null ? latestWeightRow.getWeightKg() : null;

        List<HealthStandard> standards = standardMapper.selectList(
                new LambdaQueryWrapper<HealthStandard>()
                        .eq(HealthStandard::getUserId, uid)
                        .orderByAsc(HealthStandard::getId)
        );
        return new DailyHealthOverview(todayLog, logs, standards, avgSteps, avgSleep, avgWater, latestWeight);
    }

    @Transactional
    public DailyHealthLog upsertDailyLog(UpsertDailyHealthRequest req) {
        Long uid = UserContext.currentUserId();
        LocalDate targetDate = req.logDate() != null ? req.logDate() : LocalDate.now();
        DailyHealthLog existing = logMapper.selectOne(
                new LambdaQueryWrapper<DailyHealthLog>()
                        .eq(DailyHealthLog::getUserId, uid)
                        .eq(DailyHealthLog::getLogDate, targetDate)
        );
        Instant now = Instant.now();
        if (existing == null) {
            DailyHealthLog log = new DailyHealthLog();
            log.setUserId(uid);
            log.setLogDate(targetDate);
            applyFields(log, req);
            log.setCreatedAt(now);
            log.setUpdatedAt(now);
            logMapper.insert(log);
            return log;
        }
        applyFields(existing, req);
        existing.setUpdatedAt(now);
        logMapper.updateById(existing);
        return existing;
    }

    private static void applyFields(DailyHealthLog log, UpsertDailyHealthRequest req) {
        if (req.steps() != null) log.setSteps(Math.max(0, req.steps()));
        if (req.sleepHours() != null) log.setSleepHours(Math.max(0.0, Math.min(24.0, req.sleepHours())));
        if (req.sleepQuality() != null) log.setSleepQuality(Math.clamp(req.sleepQuality(), 1, 5));
        if (req.waterMl() != null) log.setWaterMl(Math.max(0, req.waterMl()));
        if (req.weightKg() != null) log.setWeightKg(Math.max(20.0, Math.min(300.0, req.weightKg())));
        if (req.dietNote() != null) log.setDietNote(req.dietNote().trim());
        if (req.dietImages() != null) log.setDietImages(req.dietImages().trim());
    }

    @Transactional
    public void deleteLog(Long id) {
        Long uid = UserContext.currentUserId();
        DailyHealthLog log = logMapper.selectById(id);
        if (log == null || !uid.equals(log.getUserId())) {
            throw new ResourceNotFoundException("未找到日常健康记录: " + id);
        }
        logMapper.deleteById(id);
    }

    @Transactional
    public List<HealthStandard> listStandards() {
        Long uid = UserContext.currentUserId();
        ensureDefaultStandards(uid);
        return standardMapper.selectList(
                new LambdaQueryWrapper<HealthStandard>()
                        .eq(HealthStandard::getUserId, uid)
                        .orderByAsc(HealthStandard::getId)
        );
    }

    @Transactional
    public HealthStandard updateStandard(String key, UpdateStandardRequest req) {
        Long uid = UserContext.currentUserId();
        ensureDefaultStandards(uid);
        HealthStandard std = standardMapper.selectOne(
                new LambdaQueryWrapper<HealthStandard>()
                        .eq(HealthStandard::getUserId, uid)
                        .eq(HealthStandard::getStandardKey, key)
        );
        if (std == null) {
            throw new ResourceNotFoundException("未找到健康标准项: " + key);
        }
        if (req == null || req.targetValue() == null || req.targetValue() <= 0) {
            throw new IllegalArgumentException("目标标准值必须大于 0");
        }
        std.setTargetValue(req.targetValue());
        std.setUpdatedAt(Instant.now());
        standardMapper.updateById(std);
        return std;
    }

    private void ensureDefaultStandards(Long uid) {
        List<Object[]> defaults = List.of(
                new Object[]{"daily_steps", "每日步数目标", 8000.0, "步"},
                new Object[]{"sleep_duration", "每日睡眠时长", 7.5, "小时"},
                new Object[]{"daily_water", "每日饮水量", 2000.0, "ml"},
                new Object[]{"target_weight", "目标体重", 65.0, "kg"}
        );
        Set<String> existing = new HashSet<>();
        for (HealthStandard s : standardMapper.selectList(
                new LambdaQueryWrapper<HealthStandard>().eq(HealthStandard::getUserId, uid))) {
            existing.add(s.getStandardKey());
        }
        Instant now = Instant.now();
        for (Object[] row : defaults) {
            String key = (String) row[0];
            if (existing.contains(key)) continue;
            HealthStandard s = new HealthStandard();
            s.setUserId(uid);
            s.setStandardKey(key);
            s.setName((String) row[1]);
            s.setTargetValue((Double) row[2]);
            s.setUnit((String) row[3]);
            s.setUpdatedAt(now);
            standardMapper.insert(s);
        }
    }
}
