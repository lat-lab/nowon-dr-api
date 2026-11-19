package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

/** 메인 화면의 전력 현황 (참여자 메인과 운영자 메인이 같이 쓴다) */
@Getter
@Builder
@AllArgsConstructor
public class PowerStatusDto {
    /** 현재 수요전력 (kW)과 그 값을 잰 시각. 값이 없으면 null */
    private Double currentDemandKw;
    private LocalDateTime measuredAt;
    /** 오늘 최대수요 (15분 평균 기준, kW) */
    private Double todayMaxDemandKw;
    /** 설비 허용용량 (kW) */
    private Double facilityCapacityKw;
    /** 히트펌프 감축전력: 현재 조절 가능한 전력 (kW) */
    private Double heatpumpAvailKw;
    /** 전기차 공급전력: 현재 방전 가능한 전력 (kW)과 전력량 (kWh) */
    private Double evAvailKw;
    private Double evAvailKwh;
    /** 현재 수요전력 그래프 (최근 2시간, 1분 단위) */
    private List<ChartPoint> demandChart;
    private ProgressiveDto progressive;
    private PeakDto peak;
    private BasePowerDto basePower;

    @Getter
    @AllArgsConstructor
    public static class ChartPoint {
        /** HH:mm */
        private String time;
        private Double kw;
    }

    /** 누진 구간 안내 (단지 합계 기준) */
    @Getter
    @Builder
    @AllArgsConstructor
    public static class ProgressiveDto {
        /** 현재 적용 구간 (1, 2, 3) */
        private Integer tier;
        /** 다음 구간. 마지막 구간이면 null */
        private Integer nextTier;
        /** 다음 구간까지 남은 사용량 (kWh). 마지막 구간이면 null */
        private Double remainKwh;
        /** 현재 구간과 다음 구간이 시작되는 사용량 (kWh). 예: 2구간이면 200, 400 */
        private Integer tierStartKwh;
        private Integer nextTierStartKwh;
        /** 이번 달 단지 합계 사용량과 세대당 평균 (kWh) */
        private Double monthUsageKwh;
        private Double perHouseholdKwh;
        /** 기본요금 (원): 현재 구간 → 다음 구간 */
        private Integer baseCharge;
        private Integer nextBaseCharge;
        private Integer baseChargeDiff;
        /** 전력량 요금 (원/kWh): 현재 구간 → 다음 구간 */
        private Double unitPrice;
        private Double nextUnitPrice;
        private Double unitPriceDiff;
        /** 요금 계절: OTHER(1~6월, 9~12월), SUMMER(7~8월) */
        private String seasonCode;
    }

    /** 전력피크 */
    @Getter
    @AllArgsConstructor
    public static class PeakDto {
        /** 기본요금 산정기준 (kW) */
        private Double billingBasisKw;
        /** 이번 달 (kW) */
        private Double thisMonthKw;
    }

    /** 기본사용전력 */
    @Getter
    @AllArgsConstructor
    public static class BasePowerDto {
        /** 오늘 최저 전력 (kW) */
        private Double todayMinKw;
        /** 평소 기본 전력 (kW) */
        private Double usualKw;
    }
}
