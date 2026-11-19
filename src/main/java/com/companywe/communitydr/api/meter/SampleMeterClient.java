package com.companywe.communitydr.api.meter;

import com.companywe.communitydr.api.constant.CommCd;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 예시 값 생성기. 계측 API 가 연결되기 전까지 그 자리를 대신한다.
 * db/seed/sample_data.sql 의 예시 데이터와 같은 곡선이라 값이 자연스럽게 이어진다.
 * (새벽 최저 65kW, 낮 78kW 안팎, 저녁 최대 95kW 안팎)
 * 캠페인이 진행되는 시간에는 참여 세대 수만큼 수요전력을 낮춰서, 발령부터 정산까지 숫자가 움직이는 것을 볼 수 있게 한다.
 */
@Component
@ConditionalOnProperty(prefix = "cdr.meter", name = "client", havingValue = "sample", matchIfMissing = true)
public class SampleMeterClient implements MeterClient {

    /** 예시 감축: 캠페인 시간에는 참여 세대 하나당 이만큼(kW) 수요전력을 낮춘다. 감축 목표량을 넘지 않는다 */
    @Value("${cdr.meter.sample-reduction-kw-per-household:2.0}")
    private double reductionKwPerHousehold = 2.0;

    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

    @Override
    public List<RawReading> fetch(MeterDevice device, LocalDateTime from, LocalDateTime to) {
        boolean isMeter = CommCd.DvcTyp.METER.equals(device.deviceTypeCode());
        List<SampleEvent> events = isMeter ? findEvents(device.siteUuid(), from, to) : List.of();

        List<RawReading> readings = new ArrayList<>();
        for (LocalDateTime ts = from; !ts.isAfter(to); ts = ts.plusMinutes(1)) {
            Map<String, Object> data = valueAt(device.deviceTypeCode(), ts);
            if (isMeter) {
                double reduction = reductionAt(events, ts);
                if (reduction > 0) data.put("demand_kw", round1((Double) data.get("demand_kw") - reduction));
            }
            readings.add(new RawReading(ts, data));
        }
        return readings;
    }

    /** 구간에 걸친 캠페인(취소 제외)과 참여 시각. 실제 계측 API 에서는 필요 없는, 예시 값만을 위한 조회다 */
    private List<SampleEvent> findEvents(String siteUuid, LocalDateTime from, LocalDateTime to) {
        if (jdbcTemplate == null) return List.of();
        List<SampleEvent> events = jdbcTemplate.query(
                "SELECT evt_id, evt_st_dtm, evt_ed_dtm, coalesce(trgt_rdc_kw, 0) FROM dr_evt " +
                        " WHERE site_uuid = ? AND evt_stat_cd <> 'CANCELED' AND evt_st_dtm <= ? AND evt_ed_dtm > ?",
                (rs, i) -> new SampleEvent(rs.getLong(1), rs.getTimestamp(2).toLocalDateTime(),
                        rs.getTimestamp(3).toLocalDateTime(), rs.getDouble(4), new ArrayList<>()),
                siteUuid, Timestamp.valueOf(to), Timestamp.valueOf(from));
        for (SampleEvent event : events) {
            event.participatedAt().addAll(jdbcTemplate.query(
                    "SELECT prtcp_dtm FROM dr_evt_prtcp WHERE evt_id = ?",
                    (rs, i) -> rs.getTimestamp(1).toLocalDateTime(), event.eventId()));
        }
        return events;
    }

    double reductionAt(List<SampleEvent> events, LocalDateTime ts) {
        for (SampleEvent event : events) {
            if (ts.isBefore(event.start()) || !ts.isBefore(event.end())) continue;
            long joined = event.participatedAt().stream().filter(at -> !at.isAfter(ts)).count();
            return Math.min(event.targetKw(), joined * reductionKwPerHousehold);
        }
        return 0;
    }

    record SampleEvent(long eventId, LocalDateTime start, LocalDateTime end, double targetKw, List<LocalDateTime> participatedAt) {
    }

    static Map<String, Object> valueAt(String deviceTypeCode, LocalDateTime ts) {
        // SQL 의 extract(epoch from timestamp) 와 같은 값
        double epoch = ts.toEpochSecond(ZoneOffset.UTC);
        Map<String, Object> data = new LinkedHashMap<>();

        if (CommCd.DvcTyp.HEATPUMP.equals(deviceTypeCode)) {
            data.put("avail_kw", round1(53 + 3 * Math.sin(epoch / 900.0)));
        } else if (CommCd.DvcTyp.EV.equals(deviceTypeCode)) {
            data.put("avail_kw", round1(35 + 2 * Math.sin(epoch / 700.0)));
            data.put("avail_kwh", round1(350 + 10 * Math.sin(epoch / 1300.0)));
        } else {
            data.put("demand_kw", demandKw(ts));
        }
        return data;
    }

    /** 수요전력 예시 곡선 (kW) */
    static double demandKw(LocalDateTime ts) {
        double epoch = ts.toEpochSecond(ZoneOffset.UTC);
        double h = ts.getHour() + ts.getMinute() / 60.0;
        double value = 65
                + 13 / (1 + Math.exp(-(h - 7) * 1.5))
                + 15 * Math.exp(-Math.pow(h - 19.5, 2) / 4.5)
                - 13 / (1 + Math.exp(-(h - 23) * 2))
                + 1.5 * Math.sin(epoch / 173.0) + 1.0 * Math.sin(epoch / 37.0);
        return round1(value);
    }

    private static double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
