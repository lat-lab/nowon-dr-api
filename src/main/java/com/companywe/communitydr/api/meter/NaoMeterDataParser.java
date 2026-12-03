package com.companywe.communitydr.api.meter;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Map;

/**
 * 나오디지탈 iMeter 응답의 한 항목: {"dc_src":"ND…", "data_type":1, "data_time":"2026-11-28 13:07", "data_value":0.096}
 * data_value 는 1분 평균 수요전력(kW), data_time 은 그 1분의 시작 시각(한국 시간)이다.
 */
@Component
public class NaoMeterDataParser implements MeterDataParser {
    static final String METER_NO = "dc_src";
    static final String DATA_TYPE = "data_type";
    static final String DATA_TIME = "data_time";
    static final String DATA_VALUE = "data_value";

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final int TIME_LENGTH = 16;

    @Override
    public Double parseDemandKw(Map<String, Object> data) {
        if (data == null) return null;
        // data_type 은 "N분 데이터"다. 1분이 아닌 값이 오면 1분 값으로 쓰지 않는다 (원본에는 남는다)
        Double type = number(data.get(DATA_TYPE));
        if (type != null && type != 1) return null;
        return number(data.get(DATA_VALUE));
    }

    /** 초가 붙어 와도 분까지만 본다. 읽지 못하면 null */
    public static LocalDateTime parseTime(Object value) {
        if (value == null) return null;
        String text = value.toString().trim();
        if (text.length() < TIME_LENGTH) return null;
        try {
            return LocalDateTime.parse(text.substring(0, TIME_LENGTH), TIME_FORMAT);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static Double number(Object value) {
        Double number = null;
        if (value instanceof Number n) {
            number = n.doubleValue();
        } else if (value instanceof String text && !text.isBlank()) {
            try {
                number = Double.valueOf(text.trim());
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return number == null || number.isNaN() || number.isInfinite() ? null : number;
    }
}
