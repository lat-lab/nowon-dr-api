package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.ProgressiveRate;
import com.companywe.communitydr.api.domain.SiteDrConfig;
import com.companywe.communitydr.api.dto.PowerStatusDto;
import com.companywe.communitydr.api.repository.ProgressiveRateRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 메인 화면의 전력 현황을 계산한다. 건물에 계측기가 여러 대면 같은 시각의 값을 더해 건물 합계로 본다.
 *
 * - 현재 수요전력: 1분값의 최신 값
 * - 오늘 최대수요 / 오늘 최저 전력: 오늘 15분값의 최댓값 / 최솟값
 * - 누진 구간: 이번 달 단지 합계 사용량 ÷ 세대 수 → 요금표 구간
 * - 전력피크: 이번 달 최대, 기본요금 산정기준(지난 12개월 중 12·1·2·7·8·9월의 최대. 이번 달은 뺀다)
 * - 평소 기본 전력, 설비 허용용량: 건물 설정값
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PowerStatusService {
    private static final DateTimeFormatter HH_MM = DateTimeFormatter.ofPattern("HH:mm");
    private static final int CHART_MINUTES = 120;

    private final JdbcTemplate jdbcTemplate;
    private final ProgressiveRateRepository progressiveRateRepository;

    public PowerStatusDto getStatus(String siteUuid, SiteDrConfig config, int householdCount, LocalDateTime now) {
        LocalDate today = now.toLocalDate();
        Timestamp todayStart = Timestamp.valueOf(today.atStartOfDay());
        Timestamp tomorrowStart = Timestamp.valueOf(today.plusDays(1).atStartOfDay());
        LocalDate monthStart = today.withDayOfMonth(1);

        // 현재 수요전력 (최근 하루 안의 최신 값)
        Double currentKw = null;
        LocalDateTime measuredAt = null;
        List<Map<String, Object>> latest = jdbcTemplate.queryForList(
                "SELECT \"timestamp\" AS ts, sum(value) AS kw FROM smd_data_1 " +
                        " WHERE site_uuid = ? AND \"timestamp\" = (SELECT max(\"timestamp\") FROM smd_data_1 " +
                        "        WHERE site_uuid = ? AND \"timestamp\" >= ?) GROUP BY 1",
                siteUuid, siteUuid, Timestamp.valueOf(now.minusDays(1)));
        if (!latest.isEmpty()) {
            currentKw = round1(toDouble(latest.get(0).get("kw")));
            measuredAt = ((Timestamp) latest.get(0).get("ts")).toLocalDateTime();
        }

        // 오늘 최대수요, 오늘 최저 전력 (15분값 기준)
        Map<String, Object> today15 = jdbcTemplate.queryForMap(
                "SELECT max(v) AS mx, min(v) AS mn FROM (SELECT \"timestamp\", sum(value) AS v FROM smd_data_15 " +
                        " WHERE site_uuid = ? AND \"timestamp\" >= ? AND \"timestamp\" < ? GROUP BY 1) t",
                siteUuid, todayStart, tomorrowStart);
        Double todayMax = round1(toDouble(today15.get("mx")));
        Double todayMin = round1(toDouble(today15.get("mn")));

        // 그래프: 최근 2시간의 1분값
        List<PowerStatusDto.ChartPoint> chart = jdbcTemplate.query(
                "SELECT \"timestamp\" AS ts, sum(value) AS kw FROM smd_data_1 " +
                        " WHERE site_uuid = ? AND \"timestamp\" > ? AND \"timestamp\" <= ? GROUP BY 1 ORDER BY 1",
                (rs, i) -> new PowerStatusDto.ChartPoint(rs.getTimestamp("ts").toLocalDateTime().format(HH_MM),
                        round1(rs.getDouble("kw"))),
                siteUuid, Timestamp.valueOf(now.minusMinutes(CHART_MINUTES)), Timestamp.valueOf(now));

        // 유연자원: 종류별 최신 값
        Map<String, Double[]> flex = new LinkedHashMap<>();
        jdbcTemplate.query(
                "SELECT DISTINCT ON (rsrc_typ_cd) rsrc_typ_cd, avail_kw, avail_kwh FROM flex_rsrc_stat " +
                        " WHERE site_uuid = ? AND stat_dtm >= ? ORDER BY rsrc_typ_cd, stat_dtm DESC",
                rs -> {
                    flex.put(rs.getString(1), new Double[]{(Double) rs.getObject(2), (Double) rs.getObject(3)});
                },
                siteUuid, Timestamp.valueOf(now.minusDays(1)));
        Double[] heatpump = flex.getOrDefault(CommCd.DvcTyp.HEATPUMP, new Double[]{null, null});
        Double[] ev = flex.getOrDefault(CommCd.DvcTyp.EV, new Double[]{null, null});

        // 이번 달 사용량 = 어제까지의 일별 집계 + 오늘 지금까지
        double monthUsage = toDouble(jdbcTemplate.queryForObject(
                "SELECT coalesce(sum(usage_kwh), 0) FROM pwr_stat_day WHERE site_uuid = ? AND stat_dt >= ? AND stat_dt < ?",
                Double.class, siteUuid, Date.valueOf(monthStart), Date.valueOf(today)))
                + toDouble(jdbcTemplate.queryForObject(
                "SELECT coalesce(sum(value), 0) / 60 FROM smd_data_1 WHERE site_uuid = ? AND \"timestamp\" >= ? AND \"timestamp\" < ?",
                Double.class, siteUuid, todayStart, tomorrowStart));

        // 전력피크
        Double monthPeakBeforeToday = jdbcTemplate.queryForObject(
                "SELECT max(max_dmnd_kw) FROM pwr_stat_day WHERE site_uuid = ? AND stat_dt >= ? AND stat_dt < ?",
                Double.class, siteUuid, Date.valueOf(monthStart), Date.valueOf(today));
        Double thisMonthPeak = max(monthPeakBeforeToday, todayMax);
        Double billingBasis = jdbcTemplate.queryForObject(
                "SELECT max(max_dmnd_kw) FROM pwr_stat_day WHERE site_uuid = ? AND stat_dt >= ? AND stat_dt < ? " +
                        "   AND extract(month FROM stat_dt) IN (12, 1, 2, 7, 8, 9)",
                Double.class, siteUuid, Date.valueOf(monthStart.minusMonths(12)), Date.valueOf(monthStart));

        return PowerStatusDto.builder()
                .currentDemandKw(currentKw)
                .measuredAt(measuredAt)
                .todayMaxDemandKw(todayMax)
                .facilityCapacityKw(config == null ? null : config.getFacilityCapacityKw())
                .heatpumpAvailKw(heatpump[0])
                .evAvailKw(ev[0])
                .evAvailKwh(ev[1])
                .demandChart(chart)
                .progressive(ProgressiveCalculator.calculate(monthUsage, householdCount, findTiers(today), seasonOf(today)))
                .peak(new PowerStatusDto.PeakDto(round1(billingBasis), round1(thisMonthPeak)))
                .basePower(new PowerStatusDto.BasePowerDto(todayMin, config == null ? null : config.getBasePowerKw()))
                .build();
    }

    /** 요금 계절: 7~8월은 하계, 나머지는 기타계절 */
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

    private static double toDouble(Object value) {
        return value == null ? 0 : ((Number) value).doubleValue();
    }

    private static Double round1(Double value) {
        return value == null ? null : Math.round(value * 10) / 10.0;
    }

    private static Double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
