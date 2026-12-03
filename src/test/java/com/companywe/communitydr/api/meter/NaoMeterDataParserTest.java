package com.companywe.communitydr.api.meter;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class NaoMeterDataParserTest {
    private final NaoMeterDataParser parser = new NaoMeterDataParser();

    private static Map<String, Object> item(Object type, Object value) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("dc_src", "ND0000000000001");
        data.put("data_type", type);
        data.put("data_time", "2026-11-28 13:07");
        data.put("data_value", value);
        return data;
    }

    @Test
    void data_value_는_1분_평균_수요전력_kW_다() {
        assertEquals(0.096, parser.parseDemandKw(item(1, 0.096)));
        assertEquals(0.0, parser.parseDemandKw(item(1, 0)));
        assertEquals(1.44, parser.parseDemandKw(item("1", "1.44")));
    }

    @Test
    void 값이_없거나_숫자가_아니면_꺼내지_않는다() {
        assertNull(parser.parseDemandKw(item(1, null)));
        assertNull(parser.parseDemandKw(item(1, "")));
        assertNull(parser.parseDemandKw(item(1, "-")));
        assertNull(parser.parseDemandKw(item(1, "NaN")));
        assertNull(parser.parseDemandKw(null));
    }

    @Test
    void 일분_값이_아니면_1분_값으로_쓰지_않는다() {
        // data_type 은 "N분 데이터"
        assertNull(parser.parseDemandKw(item(15, 0.5)));
        // data_type 이 없으면 값을 그대로 쓴다
        Map<String, Object> noType = item(1, 0.5);
        noType.remove("data_type");
        assertEquals(0.5, parser.parseDemandKw(noType));
    }

    @Test
    void data_time_은_분_단위_구간_시작_시각이다() {
        assertEquals(LocalDateTime.of(2026, 11, 28, 13, 7), NaoMeterDataParser.parseTime("2026-11-28 13:07"));
        assertEquals(LocalDateTime.of(2026, 11, 28, 0, 0), NaoMeterDataParser.parseTime("2026-11-28 00:00"));
        assertEquals(LocalDateTime.of(2026, 11, 28, 23, 59), NaoMeterDataParser.parseTime("2026-11-28 23:59:00"));
    }

    @Test
    void 시각을_읽지_못하면_null_이다() {
        assertNull(NaoMeterDataParser.parseTime(null));
        assertNull(NaoMeterDataParser.parseTime(""));
        assertNull(NaoMeterDataParser.parseTime("202611281307"));
        assertNull(NaoMeterDataParser.parseTime("2026-13-40 99:99"));
    }
}
