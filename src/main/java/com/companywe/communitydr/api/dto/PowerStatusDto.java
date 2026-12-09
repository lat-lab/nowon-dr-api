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
    /** 가장 최근 1분 평균과 그 1분의 시작 시각. 값이 없으면 null */
    private Double currentDemandKw;
    private LocalDateTime measuredAt;
    /** 15분 수요전력 기준 */
    private Double todayMaxDemandKw;
    private Double facilityCapacityKw;
    /** 건물이 있는 행정구역의 가장 최근 값. 없으면 null */
    private WeatherDto weather;
    private Double todayPvKwh;
    /** 최근 2시간, 1분 단위 */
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

    /** 기상청 단기예보 코드를 그대로 준다 */
    @Getter
    @Builder
    @AllArgsConstructor
    public static class WeatherDto {
        private Double temperature;
        private Double humidity;
        /** 1 맑음, 3 구름많음, 4 흐림 */
        private Integer skyCode;
        /** 0 없음, 1 비, 2 비·눈, 3 눈, 4 소나기 */
        private Integer precipitationCode;
        private LocalDateTime measuredAt;
    }

    /** 누진 구간 안내 (단지 합계 기준) */
    @Getter
    @Builder
    @AllArgsConstructor
    public static class ProgressiveDto {
        private Integer tier;
        /** 마지막 구간이면 null */
        private Integer nextTier;
        /** 다음 구간까지 남은 사용량. 마지막 구간이면 null */
        private Double remainKwh;
        /** 구간이 시작되는 사용량. 예: 2구간이면 200, 400 */
        private Integer tierStartKwh;
        private Integer nextTierStartKwh;
        private Double monthUsageKwh;
        private Double perHouseholdKwh;
        /** 기본요금 (원) */
        private Integer baseCharge;
        private Integer nextBaseCharge;
        private Integer baseChargeDiff;
        /** 전력량 요금 (원/kWh) */
        private Double unitPrice;
        private Double nextUnitPrice;
        private Double unitPriceDiff;
        /** OTHER(1~6월, 9~12월), SUMMER(7~8월) */
        private String seasonCode;
    }

    @Getter
    @AllArgsConstructor
    public static class PeakDto {
        /** 기본요금 산정기준 (건물 설정 값) */
        private Double billingBasisKw;
        private Double thisMonthKw;
    }

    @Getter
    @AllArgsConstructor
    public static class BasePowerDto {
        private Double todayMinKw;
        private Double usualKw;
    }
}
