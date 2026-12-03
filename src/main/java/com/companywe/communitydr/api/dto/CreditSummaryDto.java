package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.util.List;

/** 참여자 크레딧 화면 (REQ-03-01). 세대 단위: 같은 세대의 계정은 같은 내역을 본다 */
@Getter
@Builder
@AllArgsConstructor
public class CreditSummaryDto {
    /** 확정된 크레딧(지급 대기 + 지급 완료)의 합 */
    private Integer balance;
    /** 정산 중인 크레딧 + 정산 전 캠페인의 예상 금액 */
    private Integer pendingAmount;
    private Integer expectedBalance;
    /** 끝났지만 정산 전인 캠페인의 예상 금액. 정산이 끝나면 pending 으로 바뀐다 */
    private List<EstimateDto> estimates;
    private List<ItemDto> pending;
    private List<ItemDto> history;

    @Getter
    @AllArgsConstructor
    public static class EstimateDto {
        private Long eventId;
        private LocalDate eventDate;
        private Integer creditAmount;
        /** 감축량 (kW). 계측값이 모자라면 null */
        private Double reductionKw;
    }

    @Getter
    @AllArgsConstructor
    public static class ItemDto {
        private Long creditId;
        /** SIGNUP 회원가입 / FIRST 첫 참여 / STREAK 연속 참여 / REDUCTION 감축 성과금 / GOAL 목표 달성금 / GOAL_STREAK 연속 목표 달성금 */
        private String creditTypeCode;
        private String creditTypeName;
        private Integer creditAmount;
        /** SETTLING 정산 중 / WAITING 지급 대기 / PAID 지급 완료 */
        private String creditStatusCode;
        private String creditStatusName;
        private LocalDate creditDate;
    }
}
