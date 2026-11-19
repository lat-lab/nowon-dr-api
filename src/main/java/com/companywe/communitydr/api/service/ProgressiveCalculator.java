package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.dto.PowerStatusDto;

import java.util.Comparator;
import java.util.List;

/**
 * 누진 구간 계산 (단지 합계 기준).
 * 이번 달 단지 합계 사용량을 세대 수로 나눈 세대당 평균이 요금표의 어느 구간에 있는지 찾는다.
 * 구간의 경계는 "초과"로 본다. (200kWh 까지 1구간, 200kWh 초과 2구간, 400kWh 초과 3구간)
 */
public final class ProgressiveCalculator {
    private ProgressiveCalculator() {}

    /** 요금표 한 구간 */
    public record Tier(int tierNo, int startKwh, Integer endKwh, int baseCharge, double unitPrice) {
    }

    public static PowerStatusDto.ProgressiveDto calculate(double monthUsageKwh, int householdCount,
                                                          List<Tier> tiers, String seasonCode) {
        if (tiers == null || tiers.isEmpty() || householdCount <= 0) return null;
        List<Tier> sorted = tiers.stream().sorted(Comparator.comparingInt(Tier::tierNo)).toList();

        double perHousehold = monthUsageKwh / householdCount;

        int index = 0;
        for (int i = 0; i < sorted.size(); i++) {
            if (perHousehold > sorted.get(i).startKwh()) index = i;
        }
        Tier current = sorted.get(index);
        Tier next = index + 1 < sorted.size() ? sorted.get(index + 1) : null;

        PowerStatusDto.ProgressiveDto.ProgressiveDtoBuilder builder = PowerStatusDto.ProgressiveDto.builder()
                .tier(current.tierNo())
                .tierStartKwh(current.startKwh())
                .monthUsageKwh(round1(monthUsageKwh))
                .perHouseholdKwh(round1(perHousehold))
                .baseCharge(current.baseCharge())
                .unitPrice(current.unitPrice())
                .seasonCode(seasonCode);
        if (next != null) {
            builder.nextTier(next.tierNo())
                    .nextTierStartKwh(next.startKwh())
                    .remainKwh(round1(next.startKwh() - perHousehold))
                    .nextBaseCharge(next.baseCharge())
                    .baseChargeDiff(next.baseCharge() - current.baseCharge())
                    .nextUnitPrice(next.unitPrice())
                    .unitPriceDiff(round1(next.unitPrice() - current.unitPrice()));
        }
        return builder.build();
    }

    private static double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
