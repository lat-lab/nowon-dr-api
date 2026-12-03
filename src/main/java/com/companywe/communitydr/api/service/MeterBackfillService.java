package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.meter.MeterClient;
import com.companywe.communitydr.api.meter.MeterDevice;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * 계측값 보충 수집. 평소 수집은 마지막으로 받은 시각 다음부터만 받으므로, 최근 며칠의 1분 값에서 빠진 분만 다시 요청하고
 * 채워진 구간의 집계를 다시 한다. 계측 API 에도 값이 없는 분은 채워지지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MeterBackfillService {
    /** 한 번에 다시 요청하는 최대 구간 (분) */
    static final int MAX_RANGE_MINUTES = MeterClient.MAX_RANGE_MINUTES;

    private final JdbcTemplate jdbcTemplate;
    private final MeterCollectService meterCollectService;
    private final PowerAggregateService powerAggregateService;

    /** 빠진 분을 찾는 기간 (일) */
    @Value("${cdr.meter.backfill-days:7}")
    private int backfillDays;

    /** @return 채운 1분 값 건수 */
    public int backfill(LocalDateTime now) {
        if (!meterCollectService.isEnabled()) return 0;
        int filled = 0;
        for (MeterDevice device : meterCollectService.findDevices()) {
            try {
                filled += backfillDevice(device, now);
            } catch (Exception e) {
                log.error("[meter] {} 보충 수집 실패: {}", device.meterNo(), e.getMessage(), e);
            }
        }
        return filled;
    }

    int backfillDevice(MeterDevice device, LocalDateTime now) {
        LocalDateTime since = now.truncatedTo(ChronoUnit.MINUTES).minusDays(backfillDays);
        List<LocalDateTime> missing = findMissingMinutes(device, since);
        if (missing.isEmpty()) return 0;

        int filled = 0;
        Set<LocalDate> days = new TreeSet<>();
        for (LocalDateTime[] range : toRanges(missing, MAX_RANGE_MINUTES)) {
            int count = meterCollectService.collectRange(device, range[0], range[1]);
            if (count == 0) continue;
            filled += count;

            powerAggregateService.reaggregate(device.meterId(), range[0], range[1], now);
            for (LocalDate day = range[0].toLocalDate(); !day.isAfter(range[1].toLocalDate()); day = day.plusDays(1)) {
                days.add(day);
            }
        }
        // 채워진 날의 일 피크와 그 달의 월 피크를 다시 계산한다
        for (LocalDate day : days) {
            powerAggregateService.aggregateDaily(device.meterId(), day);
        }
        if (filled > 0) {
            log.info("[meter] {} 보충 수집: 빠진 {}분 중 {}분을 채웠습니다.", device.meterNo(), missing.size(), filled);
        }
        return filled;
    }

    /** since 부터 마지막으로 값을 받은 시각까지 1분 값이 없는 분. 계측기가 처음 값을 보내기 전은 빠진 것으로 보지 않는다 */
    private List<LocalDateTime> findMissingMinutes(MeterDevice device, LocalDateTime since) {
        return jdbcTemplate.query(
                "SELECT g.ts FROM generate_series( " +
                        "         greatest(?::timestamptz, (SELECT min(start_at) FROM dr_demand_1min WHERE meter_id = ?)), " +
                        "         (SELECT max(start_at) FROM dr_demand_1min WHERE meter_id = ?), interval '1 minute') AS g(ts) " +
                        " WHERE NOT EXISTS (SELECT 1 FROM dr_demand_1min s WHERE s.meter_id = ? AND s.start_at = g.ts) " +
                        " ORDER BY 1",
                (rs, i) -> rs.getTimestamp(1).toLocalDateTime(),
                Timestamp.valueOf(since), device.meterId(), device.meterId(), device.meterId());
    }

    /** 이어진 분끼리 묶어 [시작, 끝] 구간으로 만든다. 한 구간은 maxMinutes 분을 넘지 않는다 */
    static List<LocalDateTime[]> toRanges(List<LocalDateTime> minutes, int maxMinutes) {
        List<LocalDateTime[]> ranges = new ArrayList<>();
        LocalDateTime start = null, end = null;
        for (LocalDateTime minute : minutes) {
            boolean continues = end != null && minute.equals(end.plusMinutes(1))
                    && ChronoUnit.MINUTES.between(start, minute) < maxMinutes;
            if (!continues) {
                if (start != null) ranges.add(new LocalDateTime[]{start, end});
                start = minute;
            }
            end = minute;
        }
        if (start != null) ranges.add(new LocalDateTime[]{start, end});
        return ranges;
    }
}
