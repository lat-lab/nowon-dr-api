package com.companywe.communitydr.api.service;

/**
 * 정산 계산.
 *   감축량(kWh)   = 캠페인 시간 동안의 (기준부하 − 실제 수요전력) 합계. 0 이하면 0
 *   정산 총액(원) = 감축량 × 1kWh당 단가
 *   1인당(원)     = 정산 총액 ÷ 참여자 수, 원 미만 버림 (남는 금액은 지급하지 않는다)
 * 감축 목표량은 계산에 쓰지 않는다. 목표보다 많이 줄이면 초과분도 지급한다.
 */
public final class SettlementCalculator {
    private SettlementCalculator() {}

    public record Result(double reductionKwh, int settlementAmount, int perCredit) {
    }

    /**
     * @param rawReductionKwh 계량값으로 구한 감축량 (kWh). 음수일 수 있다
     */
    public static Result calculate(double rawReductionKwh, int unitPrice, int participantCount) {
        // 감축량은 화면에 보이는 값(소수 첫째 자리)으로 맞춘 뒤 금액을 계산한다
        double reductionKwh = Math.max(0, Math.round(rawReductionKwh * 10) / 10.0);
        int settlementAmount = (int) Math.round(reductionKwh * unitPrice);
        int perCredit = participantCount > 0 ? settlementAmount / participantCount : 0;
        return new Result(reductionKwh, settlementAmount, perCredit);
    }

    /** 예정 정산금(원) = 감축 목표량 × 캠페인 시간 × 단가 */
    public static int expectedAmount(double targetReductionKw, double hours, int unitPrice) {
        return (int) Math.round(targetReductionKw * hours * unitPrice);
    }
}
