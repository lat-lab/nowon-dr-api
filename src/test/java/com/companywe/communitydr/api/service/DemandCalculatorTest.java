package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.service.DemandCalculator.Average5;
import com.companywe.communitydr.api.service.DemandCalculator.Peak;
import com.companywe.communitydr.api.service.DemandCalculator.Value;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DemandCalculatorTest {
    private static final double DELTA = 1e-9;

    private static LocalDateTime at(int hour, int minute) {
        return LocalDateTime.of(2026, 12, 1, hour, minute);
    }

    private static Value value(int hour, int minute, double kw) {
        return new Value(at(hour, minute), kw);
    }

    @Test
    void 시각을_5분과_15분_단위로_내린다() {
        assertEquals(at(13, 5), DemandCalculator.floor5(LocalDateTime.of(2026, 12, 1, 13, 7, 30)));
        assertEquals(at(13, 55), DemandCalculator.floor5(LocalDateTime.of(2026, 12, 1, 13, 59, 59)));
        assertEquals(at(13, 0), DemandCalculator.floor15(LocalDateTime.of(2026, 12, 1, 13, 0, 0)));
        assertEquals(at(13, 0), DemandCalculator.floor15(LocalDateTime.of(2026, 12, 1, 13, 14, 59)));
        assertEquals(at(13, 15), DemandCalculator.floor15(LocalDateTime.of(2026, 12, 1, 13, 15, 10)));
        assertEquals(at(23, 45), DemandCalculator.floor15(LocalDateTime.of(2026, 12, 1, 23, 59, 59)));
    }

    @Test
    void 오분_값은_그_5분에_들어온_1분_값의_평균이고_개수를_같이_남긴다() {
        List<Average5> result = DemandCalculator.to5min(List.of(
                value(13, 0, 1.0), value(13, 1, 2.0), value(13, 2, 3.0), value(13, 3, 4.0), value(13, 4, 5.0),
                value(13, 5, 10.0), value(13, 9, 20.0)));

        assertEquals(2, result.size());
        assertEquals(at(13, 0), result.get(0).startAt());
        assertEquals(3.0, result.get(0).valueKw(), DELTA);
        assertEquals(5, result.get(0).sampleCount());
        // 빠진 1분 값은 채우지 않고 들어온 것만으로 평균을 낸다
        assertEquals(at(13, 5), result.get(1).startAt());
        assertEquals(15.0, result.get(1).valueKw(), DELTA);
        assertEquals(2, result.get(1).sampleCount());
    }

    @Test
    void 일분_값이_하나도_없는_5분_구간은_만들지_않는다() {
        List<Average5> result = DemandCalculator.to5min(List.of(value(13, 2, 1.0), value(13, 17, 3.0)));

        assertEquals(List.of(at(13, 0), at(13, 15)), result.stream().map(Average5::startAt).toList());
        assertTrue(DemandCalculator.to5min(List.of()).isEmpty());
    }

    @Test
    void 십오분_수요전력은_고정_구간의_5분_값_3개의_평균이다() {
        List<Value> result = DemandCalculator.to15min(List.of(
                value(13, 0, 1.0), value(13, 5, 2.0), value(13, 10, 6.0),
                value(13, 15, 3.0), value(13, 20, 3.0), value(13, 25, 3.0)));

        assertEquals(2, result.size());
        assertEquals(at(13, 0), result.get(0).startAt());
        assertEquals(3.0, result.get(0).valueKw(), DELTA);
        assertEquals(at(13, 15), result.get(1).startAt());
        assertEquals(3.0, result.get(1).valueKw(), DELTA);
    }

    @Test
    void 오분_값_3개가_모두_있을_때만_15분_수요전력을_만든다() {
        List<Value> result = DemandCalculator.to15min(List.of(
                value(13, 0, 1.0), value(13, 10, 1.0),
                value(13, 15, 2.0), value(13, 20, 2.0), value(13, 25, 2.0),
                value(13, 40, 5.0)));

        assertEquals(1, result.size());
        assertEquals(at(13, 15), result.get(0).startAt());
        assertEquals(2.0, result.get(0).valueKw(), DELTA);
    }

    @Test
    void 십오분_구간은_겹치지_않는다_구간에_걸친_연속_3개는_15분_수요전력이_아니다() {
        List<Value> result = DemandCalculator.to15min(List.of(value(13, 5, 1.0), value(13, 10, 1.0), value(13, 15, 1.0)));

        assertTrue(result.isEmpty());
    }

    @Test
    void 피크는_15분_수요전력의_최댓값과_최솟값과_그_구간의_시작_시각이다() {
        Peak peak = DemandCalculator.peak(List.of(
                value(0, 0, 2.0), value(0, 15, 1.0), value(13, 0, 4.0), value(19, 30, 3.0)));

        assertEquals(4.0, peak.maxKw(), DELTA);
        assertEquals(at(13, 0), peak.maxAt());
        assertEquals(1.0, peak.minKw(), DELTA);
        assertEquals(at(0, 15), peak.minAt());
        // 사용량 = 15분 값 × 0.25 의 합 = (2 + 1 + 4 + 3) × 0.25
        assertEquals(2.5, peak.usageKwh(), DELTA);
    }

    @Test
    void 같은_값이_여러_번이면_먼저_나온_구간의_시각을_쓴다() {
        Peak peak = DemandCalculator.peak(List.of(
                value(19, 30, 4.0), value(8, 0, 4.0), value(3, 0, 1.0), value(2, 45, 1.0)));

        assertEquals(at(8, 0), peak.maxAt());
        assertEquals(at(2, 45), peak.minAt());
    }

    @Test
    void 하루치_96개가_같은_값이면_사용량은_값_곱하기_24시간이다() {
        List<Value> day = new ArrayList<>();
        for (int i = 0; i < 96; i++) day.add(new Value(at(0, 0).plusMinutes(15L * i), 2.0));

        assertEquals(48.0, DemandCalculator.peak(day).usageKwh(), DELTA);
    }

    @Test
    void 십오분_수요전력이_없으면_피크도_없다() {
        assertNull(DemandCalculator.peak(List.of()));
        assertNull(DemandCalculator.merge(List.of()));
    }

    @Test
    void 월_피크는_일_피크의_최대와_최소이고_사용량은_합이다() {
        Peak first = new Peak(4.0, at(13, 0), 1.0, at(3, 0), 50.0);
        Peak second = new Peak(6.0, at(13, 0).plusDays(1), 2.0, at(4, 0).plusDays(1), 60.0);
        Peak third = new Peak(5.0, at(19, 0).plusDays(2), 0.5, at(2, 0).plusDays(2), 40.5);

        Peak month = DemandCalculator.merge(List.of(first, second, third));

        assertEquals(6.0, month.maxKw(), DELTA);
        assertEquals(at(13, 0).plusDays(1), month.maxAt());
        assertEquals(0.5, month.minKw(), DELTA);
        assertEquals(at(2, 0).plusDays(2), month.minAt());
        assertEquals(150.5, month.usageKwh(), DELTA);
    }
}
