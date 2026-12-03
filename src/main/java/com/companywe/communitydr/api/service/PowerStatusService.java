package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.ProgressiveRate;
import com.companywe.communitydr.api.domain.SiteDrConfig;
import com.companywe.communitydr.api.dto.PowerStatusDto;
import com.companywe.communitydr.api.repository.ProgressiveRateRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 메인 화면의 전력 현황. 건물 설정의 기준 계측기(dr_place_config.meter_id) 값을 쓰고, 계측기나 값이 없으면 빈 값으로 답한다 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PowerStatusService {
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final int CHART_MINUTES = 120;

    private final JdbcTemplate jdbcTemplate;
    private final ProgressiveRateRepository progressiveRateRepository;
    private final SiteEnvironmentService siteEnvironmentService;

    public PowerStatusDto getStatus(UUID siteUuid, SiteDrConfig config, int householdCount, LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        LocalDate monthStart = today.withDayOfMonth(1);
        Long meterId = config == null ? null : config.getMeterId();

        Double currentKw = null;
        LocalDateTime measuredAt = null;
        Double todayMax = null;
        Double todayMin = null;
        List<PowerStatusDto.ChartPoint> chart = List.of();
        double monthUsage = 0;
        Double thisMonthPeak = null;
        Double billingBasis = null;

        if (meterId != null) {
            Timestamp todayStart = Timestamp.valueOf(today.atStartOfDay());
            Timestamp tomorrowStart = Timestamp.valueOf(today.plusDays(1).atStartOfDay());

            // 현재 수요전력: 최근 하루 안의 최신 1분 값 (계측 API 가 5분마다 몰아서 올리므로 몇 분 전 값이다)
            List<Map<String, Object>> latest = jdbcTemplate.queryForList(
                    "SELECT start_at AS ts, value_kw AS kw FROM dr_demand_1min " +
                            " WHERE meter_id = ? AND start_at >= ? AND start_at <= ? ORDER BY start_at DESC LIMIT 1",
                    meterId, Timestamp.valueOf(now.minusDays(1)), Timestamp.valueOf(now));
            if (!latest.isEmpty()) {
                currentKw = round2(toDouble(latest.get(0).get("kw")));
                measuredAt = ((Timestamp) latest.get(0).get("ts")).toLocalDateTime();
            }

            // 오늘 최대수요, 오늘 최저 전력 (15분 수요전력 기준)
            Map<String, Object> today15 = jdbcTemplate.queryForMap(
                    "SELECT max(value_kw) AS mx, min(value_kw) AS mn FROM dr_demand_15min " +
                            " WHERE meter_id = ? AND start_at >= ? AND start_at < ?",
                    meterId, todayStart, tomorrowStart);
            todayMax = round2(toDouble(today15.get("mx")));
            todayMin = round2(toDouble(today15.get("mn")));

            chart = jdbcTemplate.query(
                    "SELECT start_at, value_kw FROM dr_demand_1min " +
                            " WHERE meter_id = ? AND start_at > ? AND start_at <= ? ORDER BY start_at",
                    (rs, i) -> new PowerStatusDto.ChartPoint(rs.getTimestamp(1).toLocalDateTime().format(HH_MM),
                            round2(rs.getDouble(2))),
                    meterId, Timestamp.valueOf(now.minusMinutes(CHART_MINUTES)), Timestamp.valueOf(now));

            // 이번 달 사용량과 최대피크 (월 피크 줄은 15분 수요전력이 들어오는 대로 갱신된다)
            Map<String, Object> month = jdbcTemplate.queryForMap(
                    "SELECT max(max_kw) AS mx, sum(usage_kwh) AS kwh FROM dr_peak " +
                            " WHERE meter_id = ? AND period_type = ? AND period_start = ?",
                    meterId, CommCd.PeakPeriod.MONTH, Date.valueOf(monthStart));
            monthUsage = month.get("kwh") == null ? 0 : ((Number) month.get("kwh")).doubleValue();
            thisMonthPeak = round2(max(toDouble(month.get("mx")), todayMax));

            // 기본요금 산정기준: 지난 12개월(이번 달 제외)의 월 피크 중 12·1·2·7·8·9월의 최대
            billingBasis = round2(jdbcTemplate.queryForObject(
                    "SELECT max(max_kw) FROM dr_peak WHERE meter_id = ? AND period_type = ? " +
                            "   AND period_start >= ? AND period_start < ? " +
                            "   AND extract(month FROM period_start) IN (12, 1, 2, 7, 8, 9)",
                    Double.class, meterId, CommCd.PeakPeriod.MONTH,
                    Date.valueOf(monthStart.minusMonths(12)), Date.valueOf(monthStart)));
        }

        return PowerStatusDto.builder()
                .currentDemandKw(currentKw)
                .measuredAt(measuredAt)
                .todayMaxDemandKw(todayMax)
                .facilityCapacityKw(config == null ? null : config.getFacilityCapacityKw())
                .weather(findWeather(siteUuid, now))
                .todayPvKwh(findTodayPvKwh(siteUuid, today))
                .demandChart(chart)
                .progressive(ProgressiveCalculator.calculate(monthUsage, householdCount, findTiers(today), seasonOf(today)))
                .peak(new PowerStatusDto.PeakDto(billingBasis, thisMonthPeak))
                .basePower(new PowerStatusDto.BasePowerDto(todayMin, config == null ? null : config.getBasePowerKw()))
                .build();
    }

    /** 조회가 실패해도 메인 화면은 나와야 하므로 값 없음으로 답한다 */
    private PowerStatusDto.WeatherDto findWeather(UUID siteUuid, LocalDateTime now) {
        try {
            return siteEnvironmentService.findWeather(siteUuid, now);
        } catch (RuntimeException e) {
            log.warn("[main] 날씨 조회 실패: {}", e.getMessage());
            return null;
        }
    }

    private Double findTodayPvKwh(UUID siteUuid, LocalDate today) {
        try {
            return siteEnvironmentService.findTodayPvKwh(siteUuid, today);
        } catch (RuntimeException e) {
            log.warn("[main] 태양광 발전량 조회 실패: {}", e.getMessage());
            return null;
        }
    }

    static String seasonOf(LocalDate date) {
        int month = date.getMonthValue();
        return month == 7 || month == 8 ? CommCd.Season.SUMMER : CommCd.Season.OTHER;
    }

    /** 오늘 적용되는 요금표 (구간마다 적용 시작일이 가장 늦은 것) */
    private List<ProgressiveCalculator.Tier> findTiers(LocalDate today) {
        List<ProgressiveRate> rates = progressiveRateRepository
                .findAllBySeasonCodeAndApplyStartDateLessThanEqualOrderByTierNoAscApplyStartDateDesc(seasonOf(today), today);
        List<ProgressiveCalculator.Tier> tiers = new ArrayList<>();
        Integer lastTierNo = null;
        for (ProgressiveRate rate : rates) {
            if (rate.getTierNo().equals(lastTierNo)) continue;
            lastTierNo = rate.getTierNo();
            tiers.add(new ProgressiveCalculator.Tier(rate.getTierNo(), rate.getStartKwh(), rate.getEndKwh(),
                    rate.getBaseCharge(), rate.getUnitPrice()));
        }
        return tiers;
    }

    private static Double max(Double a, Double b) {
        if (a == null) return b;
        if (b == null) return a;
        return Math.max(a, b);
    }

    private static Double toDouble(Object value) {
        return value == null ? null : ((Number) value).doubleValue();
    }

    private static Double round2(Double value) {
        return value == null ? null : Math.round(value * 100) / 100.0;
    }
}
