package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.meter.MeterClient;
import com.companywe.communitydr.api.meter.MeterDataParser;
import com.companywe.communitydr.api.meter.MeterDevice;
import com.companywe.communitydr.api.meter.ParsedReading;
import com.companywe.communitydr.api.meter.RawReading;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 계측값 수집과 정제.
 * 1) 장치별로 "마지막으로 받은 시각" 다음부터 지금까지를 받아 온다 (꺼져 있던 구간도 여기서 채워진다)
 * 2) 받은 그대로 raw_hst 에 저장한다
 * 3) 숫자를 꺼내 smd_data_1(수요전력) 또는 flex_rsrc_stat(유연자원)에 넣는다 (같은 시각이면 덮어쓴다)
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MeterCollectService {
    private final JdbcTemplate jdbcTemplate;
    private final MeterClient meterClient;
    private final MeterDataParser meterDataParser;
    private final PartitionService partitionService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    /** 받은 값이 하나도 없는 장치는 이만큼 앞에서부터 받는다 (분) */
    @Value("${cdr.meter.initial-lookback-minutes:60}")
    private int initialLookbackMinutes;

    /** 한 번에 받는 최대 구간 (분). 오래 꺼져 있었으면 여러 번에 나눠 따라잡는다 */
    @Value("${cdr.meter.max-catchup-minutes:1440}")
    private int maxCatchupMinutes;

    public List<MeterDevice> findDevices() {
        return jdbcTemplate.query(
                "SELECT dvc_id, dvc_typ_cd, site_uuid FROM dvc WHERE NOT del_flag ORDER BY dvc_id",
                (rs, i) -> new MeterDevice(rs.getString(1), rs.getString(2), rs.getString(3)));
    }

    /** @return 새로 받은 건수 */
    @Transactional
    public int collect(MeterDevice device, LocalDateTime now) {
        LocalDateTime to = now.truncatedTo(ChronoUnit.MINUTES);
        Timestamp last = jdbcTemplate.queryForObject(
                "SELECT max(\"timestamp\") FROM raw_hst WHERE dvc_id = ?", Timestamp.class, device.deviceId());
        LocalDateTime from = last == null
                ? to.minusMinutes(initialLookbackMinutes)
                : last.toLocalDateTime().plusMinutes(1);
        if (from.isAfter(to)) return 0;

        // 오래 밀렸으면 하루치씩 나눠 받는다. 잘라 낸 구간에 값이 하나도 없으면(계측기가 하루 넘게 꺼져 있던 경우)
        // 다음 구간으로 넘어가 지금 시각까지 이어서 찾는다. 여기서 멈추면 같은 빈 구간만 계속 요청하게 된다.
        while (true) {
            boolean capped = ChronoUnit.MINUTES.between(from, to) >= maxCatchupMinutes;
            LocalDateTime windowTo = capped ? from.plusMinutes(maxCatchupMinutes - 1L) : to;

            // 받아 올 구간의 달에 파티션이 있도록 보장한다
            for (LocalDateTime month = from.withDayOfMonth(1); !month.isAfter(windowTo); month = month.plusMonths(1)) {
                partitionService.ensureMonthPartitions(month.toLocalDate());
            }

            List<RawReading> readings = meterClient.fetch(device, from, windowTo);
            if (!readings.isEmpty()) {
                saveRaw(device, readings);
                refine(device, readings);
                return readings.size();
            }
            if (!capped) return 0;
            from = windowTo.plusMinutes(1);
        }
    }

    /**
     * 보충 수집: 1분값이 빠져 있는 구간(from ~ to, 둘 다 포함)을 다시 요청해 채운다.
     * 원본이 이미 있는 시각은 원본을 다시 넣지 않는다(값을 꺼내지 못해 1분값만 비어 있던 경우).
     * @return 채운 1분값 건수
     */
    @Transactional
    public int collectRange(MeterDevice device, LocalDateTime from, LocalDateTime to) {
        for (LocalDateTime month = from.withDayOfMonth(1); !month.isAfter(to); month = month.plusMonths(1)) {
            partitionService.ensureMonthPartitions(month.toLocalDate());
        }
        List<RawReading> readings = meterClient.fetch(device, from, to);
        if (readings.isEmpty()) return 0;

        Set<Timestamp> existing = new HashSet<>(jdbcTemplate.queryForList(
                "SELECT \"timestamp\" FROM raw_hst WHERE dvc_id = ? AND \"timestamp\" >= ? AND \"timestamp\" <= ?",
                Timestamp.class, device.deviceId(), Timestamp.valueOf(from), Timestamp.valueOf(to)));
        List<RawReading> fresh = readings.stream()
                .filter(reading -> !existing.contains(Timestamp.valueOf(reading.timestamp())))
                .toList();
        if (!fresh.isEmpty()) saveRaw(device, fresh);
        return refine(device, readings);
    }

    private void saveRaw(MeterDevice device, List<RawReading> readings) {
        List<Object[]> rows = new ArrayList<>();
        for (RawReading reading : readings) {
            rows.add(new Object[]{Timestamp.valueOf(reading.timestamp()), device.deviceId(), device.siteUuid(),
                    device.deviceTypeCode(), toJson(reading)});
        }
        jdbcTemplate.batchUpdate(
                "INSERT INTO raw_hst (\"timestamp\", dvc_id, site_uuid, dvc_typ_cd, data, created_at) " +
                        "VALUES (?, ?, ?, ?, ?::json, now())", rows);
    }

    /** 정제: 원본에서 꺼낸 값을 종류별 테이블에 넣는다. 꺼낼 값이 없는 건은 건너뛴다. @return 넣은 건수 */
    private int refine(MeterDevice device, List<RawReading> readings) {
        boolean isMeter = CommCd.DvcTyp.METER.equals(device.deviceTypeCode());
        List<Object[]> rows = new ArrayList<>();
        for (RawReading reading : readings) {
            ParsedReading parsed = meterDataParser.parse(device.deviceTypeCode(), reading.data());
            Timestamp ts = Timestamp.valueOf(reading.timestamp());
            if (isMeter) {
                if (parsed.demandKw() == null) continue;
                rows.add(new Object[]{device.deviceId(), ts, device.siteUuid(), parsed.demandKw()});
            } else {
                if (parsed.availKw() == null && parsed.availKwh() == null) continue;
                rows.add(new Object[]{device.siteUuid(), device.deviceTypeCode(), ts, parsed.availKw(), parsed.availKwh()});
            }
        }
        if (rows.isEmpty()) return 0;

        if (isMeter) {
            jdbcTemplate.batchUpdate(
                    "INSERT INTO smd_data_1 (device_id, \"timestamp\", site_uuid, value) VALUES (?, ?, ?, ?) " +
                            "ON CONFLICT (device_id, \"timestamp\") DO UPDATE SET value = EXCLUDED.value, site_uuid = EXCLUDED.site_uuid",
                    rows);
        } else {
            jdbcTemplate.batchUpdate(
                    "INSERT INTO flex_rsrc_stat (site_uuid, rsrc_typ_cd, stat_dtm, avail_kw, avail_kwh) VALUES (?, ?, ?, ?, ?) " +
                            "ON CONFLICT (site_uuid, rsrc_typ_cd, stat_dtm) DO UPDATE SET avail_kw = EXCLUDED.avail_kw, avail_kwh = EXCLUDED.avail_kwh",
                    rows);
        }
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
