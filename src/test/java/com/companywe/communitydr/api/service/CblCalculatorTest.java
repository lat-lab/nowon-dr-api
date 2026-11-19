package com.companywe.communitydr.api.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 기준부하 유사일 고르기: Max(4/5) */
class CblCalculatorTest {
    private static LocalDate d(int day) {
        return LocalDate.of(2026, 11, day);
    }

    @Test
    void 최근_5일_중_사용량이_큰_4일을_고른다() {
        Map<LocalDate, Double> usage = new LinkedHashMap<>();
        usage.put(d(17), 80.0);
        usage.put(d(16), 70.0); // 최근 5일 중 가장 작다 → 빠진다
        usage.put(d(13), 78.0);
        usage.put(d(12), 79.0);
        usage.put(d(11), 77.0);
        usage.put(d(10), 90.0); // 사용량은 크지만 최근 5일이 아니다 → 대상이 아니다
        usage.put(d(9), 91.0);

        assertEquals(List.of(d(11), d(12), d(13), d(17)), CblCalculator.selectSimilarDays(usage));
    }

    @Test
    void 전체_평균의_75퍼센트_미만인_날은_먼저_뺀다() {
        Map<LocalDate, Double> usage = new LinkedHashMap<>();
        usage.put(d(17), 30.0); // 평균(약 71)의 75% 미만 → 빠진다
        usage.put(d(16), 80.0);
        usage.put(d(13), 79.0);
        usage.put(d(12), 78.0);
        usage.put(d(11), 77.0);
        usage.put(d(10), 81.0);

        List<LocalDate> days = CblCalculator.selectSimilarDays(usage);

        assertTrue(!days.contains(d(17)));
        // 남은 5일(16, 13, 12, 11, 10) 중 큰 4일
        assertEquals(List.of(d(10), d(12), d(13), d(16)), days);
    }

    @Test
    void 참고일이_4일보다_적으면_있는_날을_모두_쓴다() {
        Map<LocalDate, Double> usage = new LinkedHashMap<>();
        usage.put(d(17), 80.0);
        usage.put(d(16), 78.0);

        assertEquals(List.of(d(16), d(17)), CblCalculator.selectSimilarDays(usage));
    }

    @Test
    void 참고일이_하루도_없으면_빈_목록이다() {
        assertTrue(CblCalculator.selectSimilarDays(Map.of()).isEmpty());
        assertTrue(CblCalculator.selectSimilarDays(null).isEmpty());
    }

    @Test
    void 사용량이_같으면_최근_날짜를_먼저_고른다() {
        Map<LocalDate, Double> usage = new LinkedHashMap<>();
        for (int day : new int[]{17, 16, 13, 12, 11}) usage.put(d(day), 78.0);

        assertEquals(List.of(d(12), d(13), d(16), d(17)), CblCalculator.selectSimilarDays(usage));
    }
}
