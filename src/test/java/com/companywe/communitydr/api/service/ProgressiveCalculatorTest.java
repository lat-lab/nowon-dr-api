package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.dto.PowerStatusDto;
import com.companywe.communitydr.api.service.ProgressiveCalculator.Tier;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** 누진 구간 (단지 합계 기준): 단지 합계 ÷ 세대 수 = 세대당 평균 → 요금표 구간 */
class ProgressiveCalculatorTest {
    // 한전 주택용 저압, 기타계절
    private static final List<Tier> OTHER = List.of(
            new Tier(1, 0, 200, 910, 120.0),
            new Tier(2, 200, 400, 1600, 214.6),
            new Tier(3, 400, null, 7300, 307.3));
    private static final int HOUSEHOLDS = 32;

    private PowerStatusDto.ProgressiveDto calc(double perHouseholdKwh) {
        return ProgressiveCalculator.calculate(perHouseholdKwh * HOUSEHOLDS, HOUSEHOLDS, OTHER, "OTHER");
    }

    @Test
    void 기능정의서_예시_2구간이고_3구간까지_88kWh_남음() {
        PowerStatusDto.ProgressiveDto result = calc(312);

        assertEquals(2, result.getTier());
        assertEquals(3, result.getNextTier());
        assertEquals(88.0, result.getRemainKwh());
        assertEquals(200, result.getTierStartKwh());
        assertEquals(400, result.getNextTierStartKwh());
        // 3구간 진입 시 요금 안내: 기본요금 1,600원 → 7,300원(+5,700원), 전력량 요금 214.6원 → 307.3원(+92.7원)
        assertEquals(1600, result.getBaseCharge());
        assertEquals(7300, result.getNextBaseCharge());
        assertEquals(5700, result.getBaseChargeDiff());
        assertEquals(214.6, result.getUnitPrice());
        assertEquals(307.3, result.getNextUnitPrice());
        assertEquals(92.7, result.getUnitPriceDiff());
    }

    @Test
    void 단지_합계를_세대_수로_나눈_값으로_판정한다() {
        PowerStatusDto.ProgressiveDto result = ProgressiveCalculator.calculate(4800, 32, OTHER, "OTHER");

        assertEquals(150.0, result.getPerHouseholdKwh());
        assertEquals(4800.0, result.getMonthUsageKwh());
        assertEquals(1, result.getTier());
        assertEquals(50.0, result.getRemainKwh());
    }

    @Test
    void 구간_경계는_초과부터_다음_구간이다() {
        assertEquals(1, calc(0).getTier());
        assertEquals(1, calc(200).getTier());
        assertEquals(2, calc(200.1).getTier());
        assertEquals(2, calc(400).getTier());
        assertEquals(3, calc(400.1).getTier());
    }

    @Test
    void 마지막_구간이면_다음_구간_정보가_없다() {
        PowerStatusDto.ProgressiveDto result = calc(1700);

        assertEquals(3, result.getTier());
        assertNull(result.getNextTier());
        assertNull(result.getRemainKwh());
        assertNull(result.getBaseChargeDiff());
        assertEquals(7300, result.getBaseCharge());
    }

    @Test
    void 여름에는_여름_요금표의_구간을_쓴다() {
        List<Tier> summer = List.of(
                new Tier(1, 0, 300, 910, 120.0),
                new Tier(2, 300, 450, 1600, 214.6),
                new Tier(3, 450, null, 7300, 307.3));

        PowerStatusDto.ProgressiveDto result = ProgressiveCalculator.calculate(312.0 * 32, 32, summer, "SUMMER");

        assertEquals(2, result.getTier());
        assertEquals(138.0, result.getRemainKwh());
        assertEquals("SUMMER", result.getSeasonCode());
    }

    @Test
    void 요금표나_세대_수가_없으면_계산하지_않는다() {
        assertNull(ProgressiveCalculator.calculate(1000, 0, OTHER, "OTHER"));
        assertNull(ProgressiveCalculator.calculate(1000, 32, List.of(), "OTHER"));
    }

    @Test
    void 요금_계절은_7월과_8월만_여름이다() {
        assertEquals("SUMMER", PowerStatusService.seasonOf(java.time.LocalDate.of(2026, 7, 1)));
        assertEquals("SUMMER", PowerStatusService.seasonOf(java.time.LocalDate.of(2026, 8, 31)));
        assertEquals("OTHER", PowerStatusService.seasonOf(java.time.LocalDate.of(2026, 6, 30)));
        assertEquals("OTHER", PowerStatusService.seasonOf(java.time.LocalDate.of(2026, 9, 1)));
    }
}
