package com.companywe.communitydr.api.service;

/** 감축량 계산 (진행 중 화면과 정산이 같이 쓴다). kW 는 소수 둘째 자리까지 쓴다(계측값이 0~3 kW 라 첫째 자리로는 뭉개진다) */
public final class SettlementCalculator {
    /** 연속 참여 크레딧을 주는 주기 (회) */
    public static final int STREAK_CYCLE = 3;

    private SettlementCalculator() {}

    /** 계측값이 없으면 감축량과 목표 달성 여부가 비어 있다 */
    public record Result(Double baselineKw, Double actualKw, Double reductionKw, Boolean goalAchieved) {
        public boolean measured() {
            return reductionKw != null;
        }
    }

    /** 기준값 = 시작 직전 1시간의 평균, 실제 = 캠페인 동안의 평균 (kW). 계측값이나 목표가 없으면 null */
    public static Result calculate(Double baselineKw, Double actualKw, Double targetReductionKw) {
        // 화면에 보이는 값(소수 둘째 자리)으로 맞춘 뒤 계산해야 "기준값 − 실제 = 감축량"이 화면에서도 맞는다
        Double baseline = round2(baselineKw);
        Double actual = round2(actualKw);
        if (baseline == null || actual == null) {
            return new Result(baseline, actual, null, null);
        }
        double reduction = Math.max(0, round(baseline - actual));
        boolean goalAchieved = targetReductionKw != null && targetReductionKw > 0 && reduction >= targetReductionKw;
        return new Result(baseline, actual, reduction, goalAchieved);
    }

    /** 감축량(kWh) = 감축량(kW) × 캠페인 시간(h). 소수 둘째 자리 */
    public static double reductionKwh(double reductionKw, long durationMinutes) {
        if (reductionKw <= 0 || durationMinutes <= 0) return 0;
        return round(reductionKw * durationMinutes / 60.0);
    }

    /** 세대당 감축 성과금(원) = 감축량(kW) × 캠페인 시간(h) × 1kWh 당 금액 ÷ 참여 세대 수, 원 미만 버림 */
    public static int reductionCredit(double reductionKw, long durationMinutes, int creditPerKwh, int participantCount) {
        if (reductionKw <= 0 || durationMinutes <= 0 || creditPerKwh <= 0 || participantCount <= 0) return 0;
        // 0.01kW 단위의 정수로 바꿔 계산한다 (소수 곱셈의 오차로 1원이 깎이지 않게)
        long hundredths = Math.round(reductionKw * 100);
        return (int) (hundredths * durationMinutes * creditPerKwh / (100L * 60L * participantCount));
    }

    public static boolean isStreakReward(int consecutiveCount) {
        return consecutiveCount > 0 && consecutiveCount % STREAK_CYCLE == 0;
    }

    /** 3·6·9회는 각각의 금액, 12회부터는 3회마다 12회 금액 (원). 줄 차례가 아니면 0 */
    public static int streakCredit(int consecutiveCount, Integer credit3, Integer credit6, Integer credit9, Integer credit12) {
        if (!isStreakReward(consecutiveCount)) return 0;
        Integer credit = switch (consecutiveCount) {
            case 3 -> credit3;
            case 6 -> credit6;
            case 9 -> credit9;
            default -> credit12;
        };
        return credit == null ? 0 : Math.max(0, credit);
    }

    /** 합계가 남은 한도를 넘으면 모두 같은 비율로 줄인다(원 미만 버림). remaining 이 null 이면 한도가 없다 */
    public static int[] capToLimit(int[] amounts, Long remaining) {
        long sum = 0;
        for (int amount : amounts) sum += amount;
        if (remaining == null || sum == 0 || sum <= remaining) return amounts.clone();
        long limit = Math.max(0, remaining);
        int[] capped = new int[amounts.length];
        for (int i = 0; i < amounts.length; i++) {
            capped[i] = (int) (amounts[i] * limit / sum);
        }
        return capped;
    }

    public static Double round2(Double value) {
        return value == null ? null : round(value);
    }

    private static double round(double value) {
        return Math.round(value * 100) / 100.0;
    }
}
