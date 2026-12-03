package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.util.List;

/** 운영자 크레딧 관리 (REQ-13-01) */
@Getter
@Builder
@AllArgsConstructor
public class AdminCreditDto {
    private Long budgetCredit;
    private Long paidAmount;
    private Long settlingAmount;
    private Long waitingAmount;
    /** 예산 − (지급 완료 + 지급 대기 + 정산 중). 예산이 없으면 null */
    private Long remainingBudget;
    private List<ItemDto> settling;
    /** 확정된 크레딧 (지급 대기 + 지급 완료) */
    private PagingResponseDto<List<ItemDto>> history;

    @Getter
    @Builder
    @AllArgsConstructor
    public static class ItemDto {
        private Long creditId;
        private LocalDate creditDate;
        private String creditTypeCode;
        private String creditTypeName;
        /** 크레딧의 계기가 된 사람. 크레딧 자체는 세대에 쌓인다 */
        private String userName;
        private String dong;
        private String ho;
        private Integer creditAmount;
        private String creditStatusCode;
        private String creditStatusName;
        /** 회원가입 크레딧은 null */
        private Long eventId;

        public void setNames(String creditTypeName, String creditStatusName) {
            this.creditTypeName = creditTypeName;
            this.creditStatusName = creditStatusName;
        }
    }

    /** 메인 화면에 보여 주는 합계 */
    @Getter
    @AllArgsConstructor
    public static class TotalDto {
        private Long paidAmount;
        private Long settlingAmount;
    }

    @Getter
    @AllArgsConstructor
    public static class ConfirmResultDto {
        private Integer confirmedCount;
        private Long confirmedAmount;
    }
}
