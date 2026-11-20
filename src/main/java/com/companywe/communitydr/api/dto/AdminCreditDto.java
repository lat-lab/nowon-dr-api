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
    /** 보유 예산 크레딧 (건물 설정값) */
    private Long budgetCredit;
    /** 누적 지급 크레딧: 지급 완료의 합 */
    private Long paidAmount;
    /** 정산 예정 크레딧: 정산 중의 합 */
    private Long settlingAmount;
    /** 정산 예정 (정산 중인 크레딧 전부) */
    private List<ItemDto> settling;
    /** 적립 내역 (확정된 크레딧: 지급 대기 + 지급 완료) */
    private PagingResponseDto<List<ItemDto>> history;

    @Getter
    @Builder
    @AllArgsConstructor
    public static class ItemDto {
        private Long creditId;
        private LocalDate creditDate;
        /** SAVING 절감 성공 / STREAK 연속 참여금 / FIRST 첫 참여금 / SIGNUP 회원가입 */
        private String creditTypeCode;
        private String creditTypeName;
        private String householdName;
        private String dong;
        private String ho;
        private Integer creditAmount;
        /** SETTLING 정산 중 / WAITING 지급 대기 / PAID 지급 완료 */
        private String creditStatusCode;
        private String creditStatusName;
        /** 이벤트 차수 (회원가입 크레딧은 없다) */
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

    /** 정산 확정 결과 */
    @Getter
    @AllArgsConstructor
    public static class ConfirmResultDto {
        private Integer confirmedCount;
        private Long confirmedAmount;
    }
}
