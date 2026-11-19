package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.util.List;

/** 참여자 크레딧 화면 (REQ-03-01) */
@Getter
@Builder
@AllArgsConstructor
public class CreditSummaryDto {
    /** 보유 크레딧: 확정된 크레딧(지급 대기 + 지급 완료)의 합 */
    private Integer balance;
    /** 정산 중인 금액 */
    private Integer pendingAmount;
    /** 정산 후 보유 크레딧 = 보유 + 정산 중 */
    private Integer expectedBalance;
    /** 정산 예정 (정산 중인 크레딧) */
    private List<ItemDto> pending;
    /** 적립 내역 (확정된 크레딧) */
    private List<ItemDto> history;

    @Getter
    @AllArgsConstructor
    public static class ItemDto {
        private Long creditId;
        /** SAVING 절감 성공 / STREAK 연속 참여금 / FIRST 첫 참여금 / SIGNUP 회원가입 */
        private String creditTypeCode;
        private String creditTypeName;
        private Integer creditAmount;
        /** SETTLING 정산 중 / WAITING 지급 대기 / PAID 지급 완료 */
        private String creditStatusCode;
        private String creditStatusName;
        private LocalDate creditDate;
    }
}
