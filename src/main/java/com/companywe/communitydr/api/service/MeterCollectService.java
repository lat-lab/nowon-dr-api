package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Meter;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.domain.SiteDrConfig;
import com.companywe.communitydr.api.meter.MeterClient;
import com.companywe.communitydr.api.meter.MeterDataParser;
import com.companywe.communitydr.api.meter.MeterDevice;
import com.companywe.communitydr.api.meter.RawReading;
import com.companywe.communitydr.api.repository.MeterRepository;
import com.companywe.communitydr.api.repository.SiteDrConfigRepository;
import com.companywe.communitydr.api.repository.SiteRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 계측기 등록과 계측값 수집·정제: 받은 그대로 dr_meter_raw 에 저장하고, 1분 평균 수요전력(kW)을 꺼내 dr_demand_1min 에 넣는다.
 * 계측 API 를 부르는 동안에는 DB 트랜잭션을 잡지 않고, 받은 값을 저장할 때만 묶는다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MeterCollectService {
    /** dr_meter.meter_no 의 길이 */
    private static final int METER_NO_LENGTH = 20;
    /** 빈 답을 받은 구간은 끝난 지 이만큼 지났어야 "값이 없는 구간"으로 기억한다 (계측 API 는 5분 묶음으로 늦게 올린다) */
    private static final int EMPTY_SETTLE_MINUTES = 60;

    private final JdbcTemplate jdbcTemplate;
    private final MeterClient meterClient;
    private final MeterDataParser meterDataParser;
    private final MeterRepository meterRepository;
    private final SiteRepository siteRepository;
    private final SiteDrConfigRepository siteDrConfigRepository;
    private final TransactionTemplate transactionTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();
    /** 계측기별로 "여기까지는 값이 없다"고 확인한 시각 (같은 빈 구간을 매분 다시 요청하지 않으려는 것). 메모리에만 둔다 */
    private final Map<Long, LocalDateTime> emptyUntil = new ConcurrentHashMap<>();

    /** 받은 값이 하나도 없는 계측기는 이만큼 앞에서부터 받는다 */
    @Value("${cdr.meter.initial-lookback-minutes:60}")
    private int initialLookbackMinutes;

    /** 한 번에 받는 최대 구간. 계측 API 의 한도(24시간)를 넘지 않는다 */
    @Value("${cdr.meter.max-catchup-minutes:1440}")
    private int maxCatchupMinutes;

    public boolean isEnabled() {
        return meterClient.isEnabled();
    }

    public List<MeterDevice> findDevices() {
        return jdbcTemplate.query(
                "SELECT id, meter_no FROM dr_meter WHERE is_active ORDER BY id",
                (rs, i) -> new MeterDevice(rs.getLong(1), rs.getString(2)));
    }

    /** 계측 API 가 알려 준 장비번호 중 dr_meter 에 없는 것을 등록한다. 절전 캠페인을 하는 건물이 한 곳일 때만 한다(여러 곳이면 어느 건물 것인지 알 수 없다) */
    public int registerMeters() {
        if (!meterClient.isEnabled()) return 0;
        List<String> meterNos = meterClient.fetchMeterNos();
        if (meterNos.isEmpty()) return 0;
        Integer registered = transactionTemplate.execute(status -> saveNewMeters(meterNos));
        return registered == null ? 0 : registered;
    }

    private int saveNewMeters(List<String> meterNos) {
        List<String> fresh = new ArrayList<>();
        for (String meterNo : meterNos) {
            if (meterNo.length() > METER_NO_LENGTH) {
                log.warn("[meter] 장비번호가 {}자를 넘어 등록하지 않습니다: {}", METER_NO_LENGTH, meterNo);
            } else if (!fresh.contains(meterNo) && meterRepository.findByMeterNo(meterNo).isEmpty()) {
                fresh.add(meterNo);
            }
        }

        List<Site> sites = siteRepository.findAllDrSites();
        if (sites.size() != 1) {
            if (!fresh.isEmpty()) {
                log.warn("[meter] 절전 캠페인을 하는 건물이 {}곳이라 새 계측기 {}대를 등록하지 않았습니다. (한 곳일 때만 자동으로 등록합니다)",
                        sites.size(), fresh.size());
            }
            return 0;
        }
        Site site = sites.get(0);

        for (String meterNo : fresh) {
            meterRepository.save(Meter.builder().site(site).meterNo(meterNo).build());
            log.info("[meter] 계측기 {} 를 {} 에 등록했습니다.", meterNo, site.getSiteName());
        }

        // 건물의 기준 계측기가 비어 있으면 가장 먼저 등록된 계측기로 채운다
        SiteDrConfig config = siteDrConfigRepository.findById(site.getSiteUuid()).orElse(null);
        if (config != null && config.getMeterId() == null) {
            meterRepository.findAllBySite_SiteUuidAndActiveFlagTrue(site.getSiteUuid()).stream()
                    .min(Comparator.comparing(Meter::getMeterId))
                    .ifPresent(meter -> config.updateMeterId(meter.getMeterId()));
        }
        return fresh.size();
    }

    /** @return 새로 받은 건수 */
    public int collect(MeterDevice device, LocalDateTime now) {
        if (!meterClient.isEnabled()) return 0;
        LocalDateTime to = now.truncatedTo(ChronoUnit.MINUTES);
        LocalDateTime last = findLastDataDateTime(device);
        LocalDateTime from = last == null
                ? to.minusMinutes(initialLookbackMinutes)
                : last.plusMinutes(1);
        LocalDateTime checked = emptyUntil.get(device.meterId());
        if (checked != null && !checked.isBefore(from)) from = checked.plusMinutes(1);
        if (from.isAfter(to)) return 0;

        // 오래 밀렸으면 하루치씩 나눠 받는다. 잘라 낸 구간에 값이 하나도 없으면 다음 구간으로 넘어가 지금 시각까지 이어서 찾는다
        // (여기서 멈추면 같은 빈 구간만 계속 요청한다). 넘어간 빈 구간은 기억해 두어 다음 실행은 그 뒤부터 요청한다
        int windowMinutes = Math.max(1, Math.min(maxCatchupMinutes, MeterClient.MAX_RANGE_MINUTES));
        while (true) {
            boolean capped = ChronoUnit.MINUTES.between(from, to) >= windowMinutes;
            LocalDateTime windowTo = capped ? from.plusMinutes(windowMinutes - 1L) : to;

            List<RawReading> readings = meterClient.fetch(device.meterNo(), from, windowTo);
            if (!readings.isEmpty()) {
                LocalDateTime windowFrom = from;
                transactionTemplate.executeWithoutResult(status -> store(device, readings));
                return readings.size();
            }
            if (!capped) return 0;
            if (!windowTo.isAfter(to.minusMinutes(EMPTY_SETTLE_MINUTES))) emptyUntil.put(device.meterId(), windowTo);
            from = windowTo.plusMinutes(1);
        }
    }

    /** 보충 수집: 1분 값이 빠진 구간(from ~ to, 둘 다 포함)을 다시 요청해 채운다. @return 채운 1분 값 건수 */
    public int collectRange(MeterDevice device, LocalDateTime from, LocalDateTime to) {
        if (!meterClient.isEnabled()) return 0;
        List<RawReading> readings = meterClient.fetch(device.meterNo(), from, to);
        if (readings.isEmpty()) return 0;
        Integer refined = transactionTemplate.execute(status -> store(device, readings));
        return refined == null ? 0 : refined;
    }

    private LocalDateTime findLastDataDateTime(MeterDevice device) {
        List<Timestamp> last = jdbcTemplate.query(
                "SELECT last_data_at FROM dr_meter WHERE id = ?", (rs, i) -> rs.getTimestamp(1), device.meterId());
        return last.isEmpty() || last.get(0) == null ? null : last.get(0).toLocalDateTime();
    }

    /** 원본 → 1분 값 → 계측기의 마지막 수신 시각 순으로 저장한다. @return 1분 값을 넣은 건수 */
    private int store(MeterDevice device, List<RawReading> readings) {
        saveRaw(device, readings);
        int refined = refine(device, readings);

        LocalDateTime last = readings.get(readings.size() - 1).timestamp();
        for (RawReading reading : readings) {
            if (reading.timestamp().isAfter(last)) last = reading.timestamp();
        }
        Timestamp lastAt = Timestamp.valueOf(last);
        jdbcTemplate.update(
                "UPDATE dr_meter SET last_data_at = ?, updated_at = ? WHERE id = ? AND (last_data_at IS NULL OR last_data_at < ?)",
                lastAt, Timestamp.valueOf(LocalDateTime.now()), device.meterId(), lastAt);
        return refined;
    }

    /** 같은 계측기·같은 시각의 원본은 다시 넣지 않는다. 확인과 저장이 한 문장이라 매분 수집과 보충 수집이 동시에 넣어도 한 줄만 남는다 */
    private void saveRaw(MeterDevice device, List<RawReading> readings) {
        List<Object[]> rows = new ArrayList<>();
        for (RawReading reading : readings) {
            rows.add(new Object[]{device.meterNo(), Timestamp.valueOf(reading.timestamp()), toJson(reading)});
        }
        // created_at(받은 시각)은 테이블 기본값이 채운다
        jdbcTemplate.batchUpdate(
                "INSERT INTO dr_meter_raw (meter_no, \"timestamp\", contents) VALUES (?, ?, ?::json) " +
                        "ON CONFLICT (meter_no, \"timestamp\") DO NOTHING", rows);
    }

    /** 꺼낼 값이 없는 건은 건너뛴다. @return 값을 넣은 건수 */
    private int refine(MeterDevice device, List<RawReading> readings) {
        List<Object[]> rows = new ArrayList<>();
        for (RawReading reading : readings) {
            Double demandKw = meterDataParser.parseDemandKw(reading.data());
            if (demandKw == null) continue;
            rows.add(new Object[]{device.meterId(), Timestamp.valueOf(reading.timestamp()), demandKw});
        }
        if (rows.isEmpty()) {
            log.warn("[meter] {} 받은 {}건에서 수요전력 값을 꺼내지 못했습니다. (원본은 dr_meter_raw 에 남겼습니다)",
                    device.meterNo(), readings.size());
            return 0;
        }
        jdbcTemplate.batchUpdate(
                "INSERT INTO dr_demand_1min (meter_id, start_at, value_kw) VALUES (?, ?, ?) " +
                        "ON CONFLICT (meter_id, start_at) DO UPDATE SET value_kw = EXCLUDED.value_kw",
                rows);
        return rows.size();
    }

    private String toJson(RawReading reading) {
        try {
            return objectMapper.writeValueAsString(reading.data());
        } catch (Exception e) {
            throw new IllegalStateException("계측 원본을 JSON 으로 바꾸지 못했습니다.", e);
        }
    }
}
