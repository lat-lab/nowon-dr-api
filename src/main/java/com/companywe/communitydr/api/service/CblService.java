package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.domain.Holiday;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.EventException;
import com.companywe.communitydr.api.repository.DrEventRepository;
import com.companywe.communitydr.api.repository.HolidayRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 기준부하(CBL) 계산과 저장.
 * 기준부하는 "캠페인이 없었다면 썼을 전력"이다. 유사일 4일의 같은 시각 1분값 평균을 smd_cbl 에 저장한다.
 * 유사일 고르기(findSimilarDays)와 저장(store)을 나눈 것은, 이벤트를 저장하기 전에 발령 가능 여부를 먼저 확인하기 위해서다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CblService {
    /** 참고일을 찾으려고 거슬러 올라가는 최대 기간 (일) */
    private static final int LOOKBACK_DAYS = 60;

    private final JdbcTemplate jdbcTemplate;
    private final HolidayRepository holidayRepository;
    private final DrEventRepository drEventRepository;
    private final PartitionService partitionService;

    /** 발령할 수 있는 날인지: 평일이고 공휴일이 아니어야 한다 */
    public boolean isDispatchableDay(LocalDate date) {
        return isWeekday(date) && holidayRepository.findAllByDateBetween(date, date).isEmpty();
    }

    /**
     * 캠페인 시간대의 유사일(기준부하를 만들 날)을 고른다. DB 에 쓰지 않는다.
     * 발령을 저장하기 전에 먼저 불러서, 참고할 날이 없으면 이벤트 번호(차수)를 쓰지 않고 거절한다.
     * @throws EventException CBL_NOT_AVAILABLE 참고할 날이 하루도 없을 때
     */
    @Transactional(readOnly = true)
    public List<LocalDate> findSimilarDays(UUID siteId, LocalDateTime start, LocalDateTime end) {
        String siteUuid = siteId.toString();
        LocalDate eventDate = start.toLocalDate();
        Time startTime = Time.valueOf(start.toLocalTime());
        Time endTime = Time.valueOf(end.toLocalTime());

        // 1) 참고일 후보: 발령일 이전 평일 10일 (주말, 공휴일, 과거 발령일, 데이터가 없는 날은 건너뜀)
        LocalDate from = eventDate.minusDays(LOOKBACK_DAYS);
        Set<LocalDate> holidays = holidayRepository.findAllByDateBetween(from, eventDate).stream()
                .map(Holiday::getDate).collect(Collectors.toSet());
        Set<LocalDate> eventDays = drEventRepository
                .findAllActiveBetween(siteId, from.atStartOfDay(), eventDate.atStartOfDay()).stream()
                .map(e -> e.getEventStartDateTime().toLocalDate()).collect(Collectors.toSet());

        // 날짜별 같은 시간대 평균 사용량 (건물 합계)
        Map<LocalDate, Double> usageByDay = new TreeMap<>(java.util.Comparator.reverseOrder());
        jdbcTemplate.query(
                "SELECT d, avg(v) AS kw FROM (SELECT \"timestamp\"::date AS d, \"timestamp\" AS ts, sum(value) AS v " +
                        "  FROM smd_data_1 WHERE site_uuid = ? AND \"timestamp\" >= ? AND \"timestamp\" < ? " +
                        "   AND \"timestamp\"::time >= ? AND \"timestamp\"::time < ? GROUP BY 1, 2) q GROUP BY d",
                rs -> {
                    usageByDay.put(rs.getDate("d").toLocalDate(), rs.getDouble("kw"));
                },
                siteUuid, Timestamp.valueOf(from.atStartOfDay()), Timestamp.valueOf(eventDate.atStartOfDay()), startTime, endTime);

        Map<LocalDate, Double> candidates = new LinkedHashMap<>();
        for (Map.Entry<LocalDate, Double> entry : usageByDay.entrySet()) { // 최근 날짜부터
            LocalDate day = entry.getKey();
            if (!isWeekday(day) || holidays.contains(day) || eventDays.contains(day)) continue;
            candidates.put(day, entry.getValue());
            if (candidates.size() >= CblCalculator.CANDIDATE_DAYS) break;
        }

        // 2~3) 유사일 고르기
        List<LocalDate> similarDays = CblCalculator.selectSimilarDays(candidates);
        if (similarDays.isEmpty()) {
            throw new EventException(ErrorCode.CBL_NOT_AVAILABLE);
        }
        return similarDays;
    }

    /**
     * 유사일의 같은 시각 평균을 기준부하로 저장한다 (1분 단위, 장치별).
     * @return 기준부하 평균 (kW)
     */
    @Transactional
    public double store(DrEvent event, List<LocalDate> similarDays) {
        String siteUuid = event.getSite().getSiteUuid().toString();
        LocalDate eventDate = event.getEventStartDateTime().toLocalDate();
        Time startTime = Time.valueOf(event.getEventStartDateTime().toLocalTime());
        Time endTime = Time.valueOf(event.getEventEndDateTime().toLocalTime());

        // 4) 유사일의 같은 시각 평균 = 기준부하
        partitionService.ensureMonthPartitions(eventDate);
        jdbcTemplate.update("DELETE FROM smd_cbl WHERE evt_id = ?", event.getEventId());
        String placeholders = similarDays.stream().map(day -> "?").collect(Collectors.joining(", "));
        List<Object> params = new java.util.ArrayList<>();
        params.add(Date.valueOf(eventDate));
        params.add(event.getEventId());
        params.add(siteUuid);
        similarDays.forEach(day -> params.add(Date.valueOf(day)));
        params.add(startTime);
        params.add(endTime);
        jdbcTemplate.update(
                "INSERT INTO smd_cbl (device_id, \"timestamp\", site_uuid, evt_id, value) " +
                        "SELECT device_id, ?::date + \"timestamp\"::time, max(site_uuid), ?, round(avg(value)::numeric, 2) " +
                        "  FROM smd_data_1 WHERE site_uuid = ? AND \"timestamp\"::date IN (" + placeholders + ") " +
                        "   AND \"timestamp\"::time >= ? AND \"timestamp\"::time < ? " +
                        " GROUP BY device_id, \"timestamp\"::time " +
                        "ON CONFLICT (device_id, \"timestamp\") DO UPDATE SET value = EXCLUDED.value, evt_id = EXCLUDED.evt_id, site_uuid = EXCLUDED.site_uuid",
                params.toArray());

        Double cblKw = jdbcTemplate.queryForObject(
                "SELECT avg(v) FROM (SELECT \"timestamp\", sum(value) AS v FROM smd_cbl WHERE evt_id = ? GROUP BY 1) q",
                Double.class, event.getEventId());
        if (cblKw == null) {
            throw new EventException(ErrorCode.CBL_NOT_AVAILABLE);
        }
        log.info("[cbl] {}차 기준부하 {} kW (유사일 {})", event.getEventId(), Math.round(cblKw * 10) / 10.0, similarDays);
        return Math.round(cblKw * 10) / 10.0;
    }

    private static boolean isWeekday(LocalDate date) {
        DayOfWeek day = date.getDayOfWeek();
        return day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY;
    }
}
