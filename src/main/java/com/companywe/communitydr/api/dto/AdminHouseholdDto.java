package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

/** 운영자 참여자(거주자) 관리 (REQ-14-01) */
@Getter
@Builder
@AllArgsConstructor
public class AdminHouseholdDto {
    /** 전체 세대 수, 가입 세대 수, 가입률(%) - 검색 조건과 상관없이 건물 전체 기준 */
    private Integer totalCount;
    private Integer joinedCount;
    private Double joinRate;
    private List<ItemDto> result;
    /** 검색 조건에 맞는 세대 수 */
    private Integer total;

    @Getter
    @Builder
    @AllArgsConstructor
    public static class ItemDto {
        private Long householdId;
        private String householdName;
        private String dong;
        private String ho;
        private Boolean joined;
        /** 예상 적립 크레딧: 정산 중인 금액. 미가입 세대는 null */
        private Integer expectedCredit;
        /** 누적 적립 크레딧: 확정된 금액(지급 대기 + 지급 완료). 미가입 세대는 null */
        private Integer totalCredit;
        /** 이벤트 참여 횟수: 종료된 이벤트에 참여한 횟수. 미가입 세대는 null */
        private Integer participationCount;
    }
}
