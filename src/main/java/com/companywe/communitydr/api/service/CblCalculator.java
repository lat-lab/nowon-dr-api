package com.companywe.communitydr.api.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/**
 * 기준부하 유사일 고르기: 전력거래소 표준 Max(4/5).
 * 입력은 참고일 후보(발령일 이전 평일 최대 10일. 주말·공휴일·과거 발령일·데이터가 없는 날은 이미 빠진 상태)의
 * "캠페인과 같은 시간대 평균 사용량"이다.
 *
 * 1) 전체 평균의 75% 미만인 날은 뺀다
 * 2) 남은 날 중 최근 5일을 고른다
 * 3) 그중 사용량이 큰 4일이 유사일이다 (4일이 안 되면 있는 날 모두)
 */
public final class CblCalculator {
    public static final int CANDIDATE_DAYS = 10;
    private static final double MIN_RATIO = 0.75;
    private static final int RECENT_DAYS = 5;
    private static final int SIMILAR_DAYS = 4;

    private CblCalculator() {}

    public static List<LocalDate> selectSimilarDays(Map<LocalDate, Double> usageByDay) {
        if (usageByDay == null || usageByDay.isEmpty()) return List.of();

        double mean = usageByDay.values().stream().mapToDouble(Double::doubleValue).average().orElse(0);

        List<Map.Entry<LocalDate, Double>> kept = new ArrayList<>(usageByDay.entrySet().stream()
                .filter(entry -> entry.getValue() >= mean * MIN_RATIO)
                .toList());

        // 최근 5일
        kept.sort(Map.Entry.<LocalDate, Double>comparingByKey().reversed());
        List<Map.Entry<LocalDate, Double>> recent = new ArrayList<>(kept.subList(0, Math.min(RECENT_DAYS, kept.size())));

        // 사용량이 큰 4일 (같으면 최근 날짜 우선)
        recent.sort(Map.Entry.<LocalDate, Double>comparingByValue().reversed()
                .thenComparing(Map.Entry.<LocalDate, Double>comparingByKey().reversed()));
        return recent.subList(0, Math.min(SIMILAR_DAYS, recent.size())).stream()
                .map(Map.Entry::getKey)
                .sorted(Comparator.naturalOrder())
                .toList();
    }
}
