package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 운영자 참여자(가입자) 관리 (REQ-14-01) */
@Getter
@Builder
@AllArgsConstructor
public class AdminHouseholdDto {
    /** 전체 세대 수, 가입 세대 수(승인된 계정이 있는 세대), 가입률(%), 확인 대기 계정 수. 검색 조건과 상관없이 건물 전체 기준 */
    private Integer totalCount;
    private Integer joinedCount;
    private Double joinRate;
    private Integer pendingCount;
    private List<ItemDto> result;
    /** 검색 조건에 맞는 계정 수 */
    private Integer total;

    @Getter
    @Builder
    @AllArgsConstructor
    public static class ItemDto {
        private String userUuid;
        private String dong;
        private String ho;
        private String userName;
        /** 세대 주민등록등본과 대조한다. 생년월일을 받기 전에 가입한 계정은 null */
        private LocalDate birthDate;
        private String mobileNumber;
        private String userId;
        private String loginTypeCode;
        private String loginTypeName;
        private String householdRoleCode;
        private String householdRoleName;
        private String joinRouteCode;
        private String joinRouteName;
        private String statusCode;
        private String statusName;
        private LocalDateTime joinDateTime;
        /** 사전 등록 경로는 가입 일시와 같다 */
        private LocalDateTime approvedDateTime;
        private LocalDateTime rejectedDateTime;
        private String rejectReason;
        /** 아래 셋은 세대 기준이고 승인되지 않은 계정은 null. 정산 중인 금액 */
        private Integer expectedCredit;
        /** 확정된 금액 (지급 대기 + 지급 완료) */
        private Integer totalCredit;
        /** 종료된 이벤트에 참여한 횟수 */
        private Integer participationCount;
    }
}
