package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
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
 * 계측값 보충 수집 (매일 새벽 한 번).
 * 평소 수집은 "마지막으로 받은 시각 다음"부터만 받으므로, 그보다 앞에 생긴 빈 구간은 다시 받지 않는다.
 * (계측 API 가 잠깐 빈 답을 줬거나, 값이 늦게 올라온 경우)
 * 그래서 최근 며칠의 수요전력 1분값에서 빠진 분을 찾아 그 구간만 다시 요청하고, 채워진 구간의 15분·일별 집계를 다시 계산한다.
 * 유연자원(히트펌프·전기차)은 최신 값만 쓰므로 보충하지 않는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MeterBackfillService {
    /** 한 번에 다시 요청하는 최대 구간 (분) */
    static final int MAX_RANGE_MINUTES = 1440;

    private final JdbcTemplate jdbcTemplate;
    private final MeterCollectService meterCollectService;
    private final PowerAggregateService powerAggregateService;

    /** 빠진 분을 찾는 기간 (일) */
    @Value("${cdr.meter.backfill-days:7}")
    private int backfillDays;

    /** @return 채운 1분값 건수 */
    public int backfill(LocalDateTime now) {
        int filled = 0;
        for (MeterDevice device : meterCollectService.findDevices()) {
            if (!CommCd.DvcTyp.METER.equals(device.deviceTypeCode())) continue;
            try {
                filled += backfillDevice(device, now);
            } catch (Exception e) {
                // 한 장치가 실패해도 다른 장치는 계속한다
                log.error("[meter] {} 보충 수집 실패: {}", device.deviceId(), e.getMessage(), e);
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
        LocalDateTime finished = PowerAggregateService.floor15(now); // 아직 끝나지 않은 15분 구간은 집계하지 않는다
        for (LocalDateTime[] range : toRanges(missing, MAX_RANGE_MINUTES)) {
            int count = meterCollectService.collectRange(device, range[0], range[1]);
            if (count == 0) continue;
            filled += count;

            LocalDateTime from15 = PowerAggregateService.floor15(range[0]);
            LocalDateTime to15 = PowerAggregateService.floor15(range[1]).plusMinutes(15);
            powerAggregateService.reaggregate15min(from15, to15.isAfter(finished) ? finished : to15);
            for (LocalDate day = range[0].toLocalDate(); !day.isAfter(range[1].toLocalDate()); day = day.plusDays(1)) {
                days.add(day);
            }
        }
        // 일별 집계는 끝난 날만 다시 계산한다 (오늘 것은 내일 새벽 일별 집계가 만든다)
        for (LocalDate day : days) {
            if (day.isBefore(now.toLocalDate())) powerAggregateService.aggregateDaily(day);
        }
        log.info("[meter] {} 보충 수집: 빠진 {}분 중 {}분을 채웠습니다.", device.deviceId(), missing.size(), filled);
        return filled;
    }

    /**
     * since 부터 그 장치가 마지막으로 값을 받은 시각까지, 1분값이 없는 분.
     * 장치가 처음 값을 보내기 전은 빠진 것으로 보지 않는다.
     */
    private List<LocalDateTime> findMissingMinutes(MeterDevice device, LocalDateTime since) {
        return jdbcTemplate.query(
                "SELECT g.ts FROM generate_series( " +
                        "         greatest(?::timestamp, (SELECT min(\"timestamp\") FROM smd_data_1 WHERE device_id = ?)), " +
                        "         (SELECT max(\"timestamp\") FROM smd_data_1 WHERE device_id = ?), interval '1 minute') AS g(ts) " +
                        " WHERE NOT EXISTS (SELECT 1 FROM smd_data_1 s WHERE s.device_id = ? AND s.\"timestamp\" = g.ts) " +
                        " ORDER BY 1",
                (rs, i) -> rs.getTimestamp(1).toLocalDateTime(),
                Timestamp.valueOf(since), device.deviceId(), device.deviceId(), device.deviceId());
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
