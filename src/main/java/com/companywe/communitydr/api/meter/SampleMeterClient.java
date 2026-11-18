package com.companywe.communitydr.api.meter;

import com.companywe.communitydr.api.constant.CommCd;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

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
 */
@Component
@ConditionalOnProperty(prefix = "cdr.meter", name = "client", havingValue = "sample", matchIfMissing = true)
public class SampleMeterClient implements MeterClient {

    @Override
    public List<RawReading> fetch(MeterDevice device, LocalDateTime from, LocalDateTime to) {
        List<RawReading> readings = new ArrayList<>();
        for (LocalDateTime ts = from; !ts.isAfter(to); ts = ts.plusMinutes(1)) {
            readings.add(new RawReading(ts, valueAt(device.deviceTypeCode(), ts)));
        }
        return readings;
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
