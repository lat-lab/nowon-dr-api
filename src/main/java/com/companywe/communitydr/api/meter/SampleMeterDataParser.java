package com.companywe.communitydr.api.meter;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;

/** 예시 값 생성기가 만드는 모양({"demand_kw":..}, {"avail_kw":.., "avail_kwh":..})을 읽는다 */
@Component
@ConditionalOnProperty(prefix = "cdr.meter", name = "client", havingValue = "sample", matchIfMissing = true)
public class SampleMeterDataParser implements MeterDataParser {

    @Override
    public ParsedReading parse(String deviceTypeCode, Map<String, Object> data) {
        return new ParsedReading(number(data, "demand_kw"), number(data, "avail_kw"), number(data, "avail_kwh"));
    }

    private static Double number(Map<String, Object> data, String key) {
        Object value = data == null ? null : data.get(key);
        if (value instanceof Number number) return number.doubleValue();
        if (value instanceof String text && !text.isBlank()) {
            try {
                return Double.valueOf(text);
            } catch (NumberFormatException e) {
                return null;
            }
        }
        return null;
    }
}
