package com.companywe.communitydr.api.meter;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 예시 값 생성기와 그 값을 읽는 파서 */
class SampleMeterClientTest {
    private final SampleMeterClient client = new SampleMeterClient();
    private final SampleMeterDataParser parser = new SampleMeterDataParser();
    private final LocalDateTime day = LocalDateTime.of(2026, 11, 18, 0, 0);

    @Test
    void 요청한_구간의_값을_1분마다_하나씩_돌려준다() {
        MeterDevice meter = new MeterDevice("METER-001", "METER", "site");

        List<RawReading> readings = client.fetch(meter, day.withHour(7), day.withHour(10));

        assertEquals(181, readings.size()); // 07:00 ~ 10:00, 양 끝 포함
        assertEquals(day.withHour(7), readings.get(0).timestamp());
        assertEquals(day.withHour(10), readings.get(180).timestamp());
    }

    @Test
    void 같은_시각은_언제_요청해도_같은_값이다() {
        // 꺼져 있던 구간을 나중에 다시 받아도 값이 달라지지 않아야 한다
        assertEquals(SampleMeterClient.demandKw(day.withHour(13)), SampleMeterClient.demandKw(day.withHour(13)));
    }

    @Test
    void 수요전력은_새벽에_낮고_낮에_78kW_안팎이고_저녁에_가장_높다() {
        double dawn = SampleMeterClient.demandKw(day.withHour(4));
        double noon = SampleMeterClient.demandKw(day.withHour(13));
        double evening = SampleMeterClient.demandKw(day.withHour(19).withMinute(30));

        assertTrue(dawn > 62 && dawn < 68, "새벽 " + dawn);
        assertTrue(noon > 75 && noon < 81, "낮 " + noon);
        assertTrue(evening > 90 && evening < 97, "저녁 " + evening);
    }

    @Test
    void 캠페인_시간에는_참여_세대_수만큼_낮추되_목표량을_넘지_않는다() {
        LocalDateTime start = day.withHour(13);
        LocalDateTime end = day.withHour(13).withMinute(30);
        // 13:00 전에 3세대, 13:10 에 1세대 참여. 목표 7kW, 세대당 2kW
        SampleMeterClient.SampleEvent event = new SampleMeterClient.SampleEvent(6, start, end, 7.0,
                List.of(start.minusMinutes(5), start.minusMinutes(3), start.minusMinutes(1), start.plusMinutes(10)));
        List<SampleMeterClient.SampleEvent> events = List.of(event);

        assertEquals(0.0, client.reductionAt(events, start.minusMinutes(1)));  // 시작 전
        assertEquals(6.0, client.reductionAt(events, start));                   // 3세대 × 2kW
        assertEquals(7.0, client.reductionAt(events, start.plusMinutes(10)));   // 4세대면 8kW 지만 목표 7kW 까지만
        assertEquals(0.0, client.reductionAt(events, end));                     // 종료 시각부터는 원래대로
    }

    @Test
    void 장치_종류에_맞는_값을_꺼낸다() {
        ParsedReading meter = parser.parse("METER", SampleMeterClient.valueAt("METER", day.withHour(13)));
        ParsedReading heatpump = parser.parse("HEATPUMP", SampleMeterClient.valueAt("HEATPUMP", day.withHour(13)));
        ParsedReading ev = parser.parse("EV", SampleMeterClient.valueAt("EV", day.withHour(13)));

        assertNotNull(meter.demandKw());
        assertNull(meter.availKw());
        assertTrue(heatpump.availKw() >= 50 && heatpump.availKw() <= 56);
        assertNull(heatpump.availKwh());
        assertTrue(ev.availKw() >= 33 && ev.availKw() <= 37);
        assertTrue(ev.availKwh() >= 340 && ev.availKwh() <= 360);
    }

    @Test
    void 읽을_수_없는_원본은_값_없음으로_돌려준다() {
        ParsedReading parsed = parser.parse("METER", java.util.Map.of("demand_kw", "오류"));
        assertNull(parsed.demandKw());
        assertNull(parser.parse("METER", null).demandKw());
    }
}
