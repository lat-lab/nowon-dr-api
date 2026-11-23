package com.companywe.communitydr.api.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/**
 * 수요전력 집계.
 * - 15분: 끝난 15분 구간의 1분값 평균 → smd_data_15 (timestamp 는 구간 시작 시각)
 * - 일별: 하루의 최대수요·최저 전력(15분값 기준)과 사용량(1분값 합계 ÷ 60) → pwr_stat_day
 * 모두 "있으면 덮어쓰기"라서 여러 번 실행해도 안전하고, 빠진 구간은 다음 실행 때 한꺼번에 채운다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PowerAggregateService {
    /** 한 번에 집계하는 최대 구간. 오래 밀렸으면 여러 번에 나눠 따라잡는다 */
    private static final int MAX_CATCHUP_DAYS = 31;

    private final JdbcTemplate jdbcTemplate;
    private final PartitionService partitionService;

    /** 15분 단위로 내림 (13:07 → 13:00) */
    public static LocalDateTime floor15(LocalDateTime time) {
        LocalDateTime minute = time.truncatedTo(ChronoUnit.MINUTES);
        return minute.minusMinutes(minute.getMinute() % 15);
    }

    /**
     * 아직 집계하지 않은 15분 구간을 모두 집계한다. 직전 구간은 늦게 들어온 값을 반영하려고 한 번 더 계산한다.
     * @return 집계한 구간 수 (장치 × 구간)
     */
    @Transactional
    public int aggregate15min(LocalDateTime now) {
        LocalDateTime to = floor15(now); // 아직 끝나지 않은 구간은 제외
        Timestamp last = jdbcTemplate.queryForObject("SELECT max(\"timestamp\") FROM smd_data_15", Timestamp.class);
        LocalDateTime from;
        if (last != null) {
            from = last.toLocalDateTime().minusMinutes(15);
        } else {
            Timestamp first = jdbcTemplate.queryForObject("SELECT min(\"timestamp\") FROM smd_data_1", Timestamp.class);
            if (first == null) return 0;
            from = floor15(first.toLocalDateTime());
        }
        if (!from.isBefore(to)) return 0;
        if (from.plusDays(MAX_CATCHUP_DAYS).isBefore(to)) {
            // 오래 밀렸으면 나눠서 따라잡는다. 그 사이 1분값이 한동안 비어 있었다면 값이 다시 나오는 구간부터 시작한다
            // (빈 구간만 집계하면 진행 위치가 그대로라 다음 실행도 같은 구간에 머문다)
            Timestamp firstData = jdbcTemplate.queryForObject(
                    "SELECT min(\"timestamp\") FROM smd_data_1 WHERE \"timestamp\" >= ?", Timestamp.class, Timestamp.valueOf(from));
            if (firstData == null) return 0;
            LocalDateTime firstSlot = floor15(firstData.toLocalDateTime());
            if (firstSlot.isAfter(from)) from = firstSlot;
            if (!from.isBefore(to)) return 0;
            if (from.plusDays(MAX_CATCHUP_DAYS).isBefore(to)) to = from.plusDays(MAX_CATCHUP_DAYS);
        }

        return upsert15min(from, to);
    }

    /**
     * 지정한 구간(from 이상 to 미만, 15분 단위)의 15분값을 다시 계산한다.
     * 보충 수집으로 예전 구간의 1분값이 뒤늦게 채워졌을 때 쓴다.
     */
    @Transactional
    public int reaggregate15min(LocalDateTime from, LocalDateTime to) {
        if (!from.isBefore(to)) return 0;
        return upsert15min(from, to);
    }

    private int upsert15min(LocalDateTime from, LocalDateTime to) {
        for (LocalDateTime month = from.withDayOfMonth(1); !month.isAfter(to); month = month.plusMonths(1)) {
            partitionService.ensureMonthPartitions(month.toLocalDate());
        }

        return jdbcTemplate.update(
                "INSERT INTO smd_data_15 (device_id, \"timestamp\", site_uuid, value) " +
                        "SELECT device_id, date_bin('15 minutes', \"timestamp\", TIMESTAMP '2000-01-01') AS slot, " +
                        "       max(site_uuid), round(avg(value)::numeric, 2) " +
                        "  FROM smd_data_1 " +
                        " WHERE \"timestamp\" >= ? AND \"timestamp\" < ? " +
                        " GROUP BY device_id, slot " +
                        "ON CONFLICT (device_id, \"timestamp\") DO UPDATE SET value = EXCLUDED.value, site_uuid = EXCLUDED.site_uuid",
                Timestamp.valueOf(from), Timestamp.valueOf(to));
    }

    /** 하루치 일별 집계. 건물에 계측기가 여러 대면 같은 시각의 값을 더해 건물 합계로 계산한다 */
    @Transactional
    public int aggregateDaily(LocalDate day) {
        Timestamp start = Timestamp.valueOf(day.atStartOfDay());
        Timestamp end = Timestamp.valueOf(day.plusDays(1).atStartOfDay());
        return jdbcTemplate.update(
                "INSERT INTO pwr_stat_day (site_uuid, stat_dt, max_dmnd_kw, min_dmnd_kw, usage_kwh) " +
                        "SELECT a.site_uuid, ?, a.mx, a.mn, b.kwh " +
                        "  FROM (SELECT site_uuid, max(v) AS mx, min(v) AS mn " +
                        "          FROM (SELECT site_uuid, \"timestamp\", sum(value) AS v FROM smd_data_15 " +
                        "                 WHERE \"timestamp\" >= ? AND \"timestamp\" < ? AND site_uuid IS NOT NULL " +
                        "                 GROUP BY site_uuid, \"timestamp\") q " +
                        "         GROUP BY site_uuid) a " +
                        "  JOIN (SELECT site_uuid, round((sum(value) / 60)::numeric, 1) AS kwh FROM smd_data_1 " +
                        "         WHERE \"timestamp\" >= ? AND \"timestamp\" < ? AND site_uuid IS NOT NULL " +
                        "         GROUP BY site_uuid) b USING (site_uuid) " +
                        "ON CONFLICT (site_uuid, stat_dt) DO UPDATE SET max_dmnd_kw = EXCLUDED.max_dmnd_kw, " +
                        "       min_dmnd_kw = EXCLUDED.min_dmnd_kw, usage_kwh = EXCLUDED.usage_kwh",
                Date.valueOf(day), start, end, start, end);
    }

    /**
     * 어제까지 빠진 날을 모두 집계한다. 어제는 늦게 채워진 값을 반영하려고 항상 다시 계산한다.
     * @return 집계한 날 수
     */
    public int aggregateDailyCatchUp(LocalDate today) {
        LocalDate yesterday = today.minusDays(1);
        Date last = jdbcTemplate.queryForObject("SELECT max(stat_dt) FROM pwr_stat_day", Date.class);
        LocalDate from;
        if (last != null) {
            from = last.toLocalDate().plusDays(1);
        } else {
            Timestamp first = jdbcTemplate.queryForObject("SELECT min(\"timestamp\") FROM smd_data_15", Timestamp.class);
            if (first == null) return 0;
            from = first.toLocalDateTime().toLocalDate();
        }
        if (from.isAfter(yesterday)) from = yesterday;
        if (from.plusDays(MAX_CATCHUP_DAYS).isBefore(yesterday)) from = yesterday.minusDays(MAX_CATCHUP_DAYS);

        int days = 0;
        for (LocalDate day = from; !day.isAfter(yesterday); day = day.plusDays(1)) {
            aggregateDaily(day);
            days++;
        }
        return days;
    }
}
