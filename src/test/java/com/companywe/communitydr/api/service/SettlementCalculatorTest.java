package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.service.SettlementCalculator.Result;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettlementCalculatorTest {

    @Test
    void 기준값에서_실제를_빼면_감축량이다() {
        Result result = SettlementCalculator.calculate(1.82, 1.37, 0.3);

        assertEquals(1.82, result.baselineKw());
        assertEquals(1.37, result.actualKw());
        assertEquals(0.45, result.reductionKw());
        assertTrue(result.goalAchieved());
    }

    @Test
    void 소수_둘째_자리로_맞춘_뒤_뺀다() {
        // 화면에 1.82 − 1.37 로 보이면 감축량도 0.45 여야 한다
        Result result = SettlementCalculator.calculate(1.8249, 1.3651, null);

        assertEquals(1.82, result.baselineKw());
        assertEquals(1.37, result.actualKw());
        assertEquals(0.45, result.reductionKw());
    }

    @Test
    void 실제가_기준값보다_많으면_감축량은_0이다() {
        Result result = SettlementCalculator.calculate(1.5, 2.1, 0.2);

        assertEquals(0.0, result.reductionKw());
        assertFalse(result.goalAchieved());
    }

    @Test
    void 감축량이_목표와_같으면_달성이다() {
        assertTrue(SettlementCalculator.calculate(2.0, 1.5, 0.5).goalAchieved());
        assertFalse(SettlementCalculator.calculate(2.0, 1.51, 0.5).goalAchieved());
    }

    @Test
    void 목표가_없으면_달성이_아니다() {
        assertFalse(SettlementCalculator.calculate(2.0, 1.0, null).goalAchieved());
        assertFalse(SettlementCalculator.calculate(2.0, 1.0, 0.0).goalAchieved());
    }

    @Test
    void 계측값이_없으면_감축량을_비운다() {
        Result noBaseline = SettlementCalculator.calculate(null, 1.0, 0.5);
        Result noActual = SettlementCalculator.calculate(1.0, null, 0.5);

        assertNull(noBaseline.reductionKw());
        assertNull(noBaseline.goalAchieved());
        assertFalse(noBaseline.measured());
        assertNull(noActual.reductionKw());
        assertFalse(noActual.measured());
    }

    @Test
    void 감축_성과금은_kWh에_단가를_곱해_세대가_똑같이_나누고_원_미만은_버린다() {
        assertEquals(166, SettlementCalculator.reductionCredit(1.0, 60, 500, 3)); // 1kWh × 500 ÷ 3 = 166.66…
        assertEquals(225, SettlementCalculator.reductionCredit(0.45, 60, 500, 1)); // 소수 곱셈 오차로 224원이 되지 않는다
        assertEquals(0, SettlementCalculator.reductionCredit(0, 60, 500, 3));
        assertEquals(0, SettlementCalculator.reductionCredit(1.0, 60, 500, 0));
    }

    @Test
    void 감축량_kWh는_캠페인_시간을_곱한다() {
        assertEquals(1.0, SettlementCalculator.reductionKwh(2.0, 30));
        assertEquals(4.0, SettlementCalculator.reductionKwh(2.0, 120));
        assertEquals(500, SettlementCalculator.reductionCredit(2.0, 30, 500, 1));
        assertEquals(2000, SettlementCalculator.reductionCredit(2.0, 120, 500, 1));
        // 20kWh × 500 ÷ 60세대 = 166.66…
        assertEquals(166, SettlementCalculator.reductionCredit(20.0, 60, 500, 60));
    }

    @Test
    void 연속_참여_크레딧은_3회마다_준다() {
        assertFalse(SettlementCalculator.isStreakReward(0));
        assertFalse(SettlementCalculator.isStreakReward(2));
        assertTrue(SettlementCalculator.isStreakReward(3));
        assertFalse(SettlementCalculator.isStreakReward(4));
        assertTrue(SettlementCalculator.isStreakReward(6));
    }

    @Test
    void 연속_참여_크레딧은_단계마다_금액이_다르고_12회부터는_3회마다_같다() {
        int[] expected = {0, 0, 0, 3000, 0, 0, 6000, 0, 0, 10000, 0, 0, 15000, 0, 0, 15000, 0, 0, 15000};
        for (int count = 0; count < expected.length; count++) {
            assertEquals(expected[count], SettlementCalculator.streakCredit(count, 3000, 6000, 10000, 15000), count + "회");
        }
        assertEquals(0, SettlementCalculator.streakCredit(6, 3000, null, 10000, 15000));
    }

    @Test
    void 한도가_모자라면_모두_같은_비율로_줄인다() {
        assertArrayEquals(new int[]{3000, 3000}, SettlementCalculator.capToLimit(new int[]{3000, 3000}, null));
        assertArrayEquals(new int[]{3000, 3000}, SettlementCalculator.capToLimit(new int[]{3000, 3000}, 6000L));
        assertArrayEquals(new int[]{1500, 1500}, SettlementCalculator.capToLimit(new int[]{3000, 3000}, 3000L));
        assertArrayEquals(new int[]{333, 666}, SettlementCalculator.capToLimit(new int[]{1000, 2000}, 1000L)); // 원 미만 버림, 합계 ≤ 한도
        assertArrayEquals(new int[]{0, 0}, SettlementCalculator.capToLimit(new int[]{3000, 3000}, 0L));
        assertArrayEquals(new int[]{0, 0}, SettlementCalculator.capToLimit(new int[]{3000, 3000}, -500L)); // 이미 넘어 있어도 음수는 없다
        assertArrayEquals(new int[]{0, 0}, SettlementCalculator.capToLimit(new int[]{0, 0}, -500L));
    }
}
