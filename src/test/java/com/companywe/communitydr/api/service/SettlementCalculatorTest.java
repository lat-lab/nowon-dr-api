package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.service.SettlementCalculator.Result;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 정산: 감축량 × 단가 ÷ 참여자 수 (원 미만 버림) */
class SettlementCalculatorTest {

    @Test
    void 설계_예시_100kWh_100원_30명이면_1인당_333원() {
        Result result = SettlementCalculator.calculate(100, 100, 30);

        assertEquals(100.0, result.reductionKwh());
        assertEquals(10_000, result.settlementAmount());
        assertEquals(333, result.perCredit()); // 10,000 ÷ 30 = 333.33… → 333원, 10원은 지급하지 않는다
    }

    @Test
    void 예시_데이터_5차_17kWh_500원_19세대면_447원() {
        Result result = SettlementCalculator.calculate(17.0, 500, 19);

        assertEquals(8_500, result.settlementAmount());
        assertEquals(447, result.perCredit());
    }

    @Test
    void 감축량은_소수_첫째_자리로_맞춘_뒤_금액을_계산한다() {
        Result result = SettlementCalculator.calculate(17.04, 500, 19);

        assertEquals(17.0, result.reductionKwh());
        assertEquals(8_500, result.settlementAmount()); // 화면의 17.0 kWh × 500원과 같아야 한다
    }

    @Test
    void 감축량이_0_이하면_지급액은_0원이다() {
        assertEquals(new Result(0, 0, 0), SettlementCalculator.calculate(0, 500, 10));
        assertEquals(new Result(0, 0, 0), SettlementCalculator.calculate(-3.2, 500, 10));
    }

    @Test
    void 참여자가_없으면_1인당_금액은_0원이다() {
        Result result = SettlementCalculator.calculate(17.0, 500, 0);

        assertEquals(8_500, result.settlementAmount());
        assertEquals(0, result.perCredit());
    }

    @Test
    void 목표와_상관없이_줄인_만큼_계산한다() {
        // 목표 40kW × 0.5시간 = 20kWh 인 캠페인에서
        assertEquals(15_000, SettlementCalculator.calculate(30, 500, 10).settlementAmount()); // 초과분도 지급
        assertEquals(2_500, SettlementCalculator.calculate(5, 500, 10).settlementAmount());   // 적게 줄이면 줄인 만큼
    }

    @Test
    void 참여자가_한_명이면_전액을_받는다() {
        assertEquals(8_500, SettlementCalculator.calculate(17.0, 500, 1).perCredit());
    }

    @Test
    void 예정_정산금은_목표_곱하기_시간_곱하기_단가() {
        assertEquals(10_000, SettlementCalculator.expectedAmount(40, 0.5, 500)); // 40kW × 0.5시간 × 500원
        assertEquals(11_250, SettlementCalculator.expectedAmount(30, 0.75, 500)); // 45분
    }
}
