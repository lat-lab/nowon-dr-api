package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.service.DemandCalculator.Average5;
import com.companywe.communitydr.api.service.DemandCalculator.Peak;
import com.companywe.communitydr.api.service.DemandCalculator.Value;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * 수요전력 집계. 나오 API 는 1분 값만 주므로 5분·15분·피크는 여기서 계산한다 (규칙은 {@link DemandCalculator}).
 * 모두 "있으면 덮어쓰기"라서 여러 번 실행해도 안전하고, 빠진 구간은 다음 실행 때 한꺼번에 채운다.
 */
@Service
@RequiredArgsConstructor
public class PowerAggregateService {
    /** 오래 밀렸으면 이만큼씩 나눠 읽어 계산한다 */
    private static final int CHUNK_DAYS = 31;
    /** 일별 보정이 한 번에 거슬러 올라가는 최대 날 수 */
    private static final int MAX_CATCHUP_DAYS = 31;
    /** 늦게 들어온 값을 반영하려고 매번 다시 계산하는 직전 구간 */
    private static final int RECALC_MINUTES = 15;

    private static final String TABLE_1MIN = "dr_demand_1min";
    private static final String TABLE_5MIN = "dr_demand_5min";
    private static final String TABLE_15MIN = "dr_demand_15min";

    private final JdbcTemplate jdbcTemplate;

    /** 아직 집계하지 않은 5분·15분 값을 만들고 그 날과 달의 피크를 갱신한다. @return 만든 15분 수요전력 수 (계측기 × 구간) */
    @Transactional
    public int aggregate15min(LocalDateTime now) {
        int count = 0;
        for (Long meterId : findMeterIds()) {
            count += aggregateMeter(meterId, now);
        }
        return count;
    }

    private int aggregateMeter(Long meterId, LocalDateTime now) {
        // 5분: 마지막으로 만든 구간의 15분 앞부터 지금 진행 중인 구간까지
        LocalDateTime last5 = findTime("SELECT max(start_at) FROM " + TABLE_5MIN + " WHERE meter_id = ?", meterId);
        LocalDateTime from5 = last5 != null
                ? last5.minusMinutes(RECALC_MINUTES)
                : findTime("SELECT min(start_at) FROM " + TABLE_1MIN + " WHERE meter_id = ?", meterId);
        if (from5 != null) {
            upsert5min(meterId, DemandCalculator.floor5(from5), DemandCalculator.floor5(now).plusMinutes(5));
        }

        // 15분: 마지막으로 만든 구간의 하나 앞부터 방금 끝난 구간까지 (아직 끝나지 않은 구간은 제외)
        LocalDateTime last15 = findTime("SELECT max(start_at) FROM " + TABLE_15MIN + " WHERE meter_id = ?", meterId);
        LocalDateTime from15 = last15 != null
                ? last15.minusMinutes(15)
                : findTime("SELECT min(start_at) FROM " + TABLE_5MIN + " WHERE meter_id = ?", meterId);
        if (from15 == null) return 0;
        List<Value> made = upsert15min(meterId, DemandCalculator.floor15(from15), DemandCalculator.floor15(now));

        Set<LocalDate> days = new TreeSet<>();
        for (Value value : made) days.add(value.startAt().toLocalDate());
        upsertPeaks(meterId, days);
        return made.size();
    }

    /** 보충 수집으로 뒤늦게 채워진 구간(from ~ to 분, 둘 다 포함)의 5분·15분 값을 다시 계산한다. 피크는 aggregateDaily 로 따로 한다 */
    @Transactional
    public int reaggregate(Long meterId, LocalDateTime from, LocalDateTime to, LocalDateTime now) {
        LocalDateTime start = DemandCalculator.floor15(from);
        LocalDateTime end = DemandCalculator.floor15(to).plusMinutes(15);
        upsert5min(meterId, start, end);

        LocalDateTime finished = DemandCalculator.floor15(now); // 아직 끝나지 않은 15분 구간은 만들지 않는다
        return upsert15min(meterId, start, end.isAfter(finished) ? finished : end).size();
    }

    /** 그날의 일 피크와 그날이 든 달의 월 피크를 다시 계산한다. @return 만든 일 피크 수 */
    @Transactional
    public int aggregateDaily(LocalDate day) {
        int count = 0;
        for (Long meterId : findMeterIds()) {
            count += aggregateDaily(meterId, day);
        }
        return count;
    }

    @Transactional
    public int aggregateDaily(Long meterId, LocalDate day) {
        return upsertPeaks(meterId, Set.of(day));
    }

    /** 마지막으로 만든 날부터 오늘까지 피크를 다시 계산한다. 어제는 늦게 채워진 값을 반영하려고 항상 다시 계산한다 */
    public int aggregateDailyCatchUp(LocalDate today) {
        LocalDate yesterday = today.minusDays(1);
        Date last = jdbcTemplate.queryForObject(
                "SELECT max(period_start) FROM dr_peak WHERE period_type = ?", Date.class, CommCd.PeakPeriod.DAY);
        LocalDate from;
        if (last != null) {
            from = last.toLocalDate();
        } else {
            Timestamp first = jdbcTemplate.queryForObject("SELECT min(start_at) FROM " + TABLE_15MIN, Timestamp.class);
            if (first == null) return 0;
            from = first.toLocalDateTime().toLocalDate();
        }
        if (from.isAfter(yesterday)) from = yesterday;
        if (from.isBefore(today.minusDays(MAX_CATCHUP_DAYS))) from = today.minusDays(MAX_CATCHUP_DAYS);

        int days = 0;
        for (LocalDate day = from; !day.isAfter(today); day = day.plusDays(1)) {
            aggregateDaily(day);
            days++;
        }
        return days;
    }

    private void upsert5min(Long meterId, LocalDateTime from, LocalDateTime to) {
        for (LocalDateTime start = from; start.isBefore(to); start = start.plusDays(CHUNK_DAYS)) {
            LocalDateTime end = start.plusDays(CHUNK_DAYS).isAfter(to) ? to : start.plusDays(CHUNK_DAYS);
            List<Object[]> rows = new ArrayList<>();
            for (Average5 average : DemandCalculator.to5min(findValues(TABLE_1MIN, meterId, start, end))) {
                rows.add(new Object[]{meterId, Timestamp.valueOf(average.startAt()), average.valueKw(), average.sampleCount()});
            }
            if (rows.isEmpty()) continue;
            jdbcTemplate.batchUpdate(
                    "INSERT INTO " + TABLE_5MIN + " (meter_id, start_at, value_kw, sample_count) VALUES (?, ?, ?, ?) " +
                            "ON CONFLICT (meter_id, start_at) DO UPDATE SET value_kw = EXCLUDED.value_kw, sample_count = EXCLUDED.sample_count",
                    rows);
        }
    }

    private List<Value> upsert15min(Long meterId, LocalDateTime from, LocalDateTime to) {
        List<Value> made = new ArrayList<>();
        for (LocalDateTime start = from; start.isBefore(to); start = start.plusDays(CHUNK_DAYS)) {
            LocalDateTime end = start.plusDays(CHUNK_DAYS).isAfter(to) ? to : start.plusDays(CHUNK_DAYS);
            List<Value> values = DemandCalculator.to15min(findValues(TABLE_5MIN, meterId, start, end));
            if (values.isEmpty()) continue;
            List<Object[]> rows = new ArrayList<>();
            for (Value value : values) {
                rows.add(new Object[]{meterId, Timestamp.valueOf(value.startAt()), value.valueKw()});
            }
            jdbcTemplate.batchUpdate(
                    "INSERT INTO " + TABLE_15MIN + " (meter_id, start_at, value_kw) VALUES (?, ?, ?) " +
                            "ON CONFLICT (meter_id, start_at) DO UPDATE SET value_kw = EXCLUDED.value_kw",
                    rows);
            made.addAll(values);
        }
        return made;
    }

    /** 월 피크는 일 피크에서 다시 만든다. @return 만든 일 피크 수 */
    private int upsertPeaks(Long meterId, Set<LocalDate> days) {
        int count = 0;
        Set<LocalDate> months = new TreeSet<>();
        for (LocalDate day : days) {
            Peak peak = DemandCalculator.peak(
                    findValues(TABLE_15MIN, meterId, day.atStartOfDay(), day.plusDays(1).atStartOfDay()));
            if (peak == null) continue;
            upsertPeak(meterId, CommCd.PeakPeriod.DAY, day, peak);
            months.add(day.withDayOfMonth(1));
            count++;
        }
        for (LocalDate month : months) {
            Peak peak = DemandCalculator.merge(findDayPeaks(meterId, month, month.plusMonths(1)));
            if (peak != null) upsertPeak(meterId, CommCd.PeakPeriod.MONTH, month, peak);
        }
        return count;
    }

    private void upsertPeak(Long meterId, String periodType, LocalDate periodStart, Peak peak) {
        jdbcTemplate.update(
                "INSERT INTO dr_peak (meter_id, period_type, period_start, max_kw, max_at, min_kw, min_at, usage_kwh, updated_at) " +
                        "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?) " +
                        "ON CONFLICT (meter_id, period_type, period_start) DO UPDATE SET max_kw = EXCLUDED.max_kw, " +
                        "       max_at = EXCLUDED.max_at, min_kw = EXCLUDED.min_kw, min_at = EXCLUDED.min_at, " +
                        "       usage_kwh = EXCLUDED.usage_kwh, updated_at = EXCLUDED.updated_at",
                meterId, periodType, Date.valueOf(periodStart), peak.maxKw(), toTimestamp(peak.maxAt()),
                peak.minKw(), toTimestamp(peak.minAt()), peak.usageKwh(), Timestamp.valueOf(LocalDateTime.now()));
    }

    private List<Long> findMeterIds() {
        return jdbcTemplate.queryForList("SELECT id FROM dr_meter ORDER BY id", Long.class);
    }

    private LocalDateTime findTime(String sql, Long meterId) {
        Timestamp time = jdbcTemplate.queryForObject(sql, Timestamp.class, meterId);
        return time == null ? null : time.toLocalDateTime();
    }

    /** 구간 시작이 from 이상 to 미만인 값 (시각 순서) */
    private List<Value> findValues(String table, Long meterId, LocalDateTime from, LocalDateTime to) {
        return jdbcTemplate.query(
                "SELECT start_at, value_kw FROM " + table + " WHERE meter_id = ? AND start_at >= ? AND start_at < ? ORDER BY start_at",
                (rs, i) -> new Value(rs.getTimestamp(1).toLocalDateTime(), rs.getDouble(2)),
                meterId, Timestamp.valueOf(from), Timestamp.valueOf(to));
    }

    private List<Peak> findDayPeaks(Long meterId, LocalDate from, LocalDate to) {
        return jdbcTemplate.query(
                "SELECT max_kw, max_at, min_kw, min_at, usage_kwh FROM dr_peak " +
                        " WHERE meter_id = ? AND period_type = ? AND period_start >= ? AND period_start < ? " +
                        "   AND max_kw IS NOT NULL AND min_kw IS NOT NULL ORDER BY period_start",
                (rs, i) -> new Peak(rs.getDouble(1), toLocalDateTime(rs.getTimestamp(2)),
                        rs.getDouble(3), toLocalDateTime(rs.getTimestamp(4)), rs.getDouble(5)),
                meterId, CommCd.PeakPeriod.DAY, Date.valueOf(from), Date.valueOf(to));
    }

    private static Timestamp toTimestamp(LocalDateTime time) {
        return time == null ? null : Timestamp.valueOf(time);
    }

    private static LocalDateTime toLocalDateTime(Timestamp time) {
        return time == null ? null : time.toLocalDateTime();
    }
}
