package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

/** 운영자 이벤트 관리 화면 (REQ-15-01) */
public final class AdminEventDto {
    private AdminEventDto() {}

    @Getter
    @AllArgsConstructor
    public static class ListDto {
        private List<EventResponseDto> active;
        private PagingResponseDto<List<EventResponseDto>> history;
    }

    /** 수동 발령 창에 필요한 값 */
    @Getter
    @AllArgsConstructor
    public static class OptionsDto {
        private Long nextEventNo;
        private List<SiteDto> sites;
        /** 알림을 켠 승인된 주민 수 (세대 수가 아니다) */
        private Integer alarmTargetCount;
        /** 감축 성과금 단가의 기본값 (원/kW) */
        private Integer defaultCreditPerKw;
    }

    @Getter
    @AllArgsConstructor
    public static class SiteDto {
        private String siteUuid;
        private String siteName;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    public static class ParticipantsDto {
        private EventResponseDto event;
        private Integer householdCount;
        private Integer guideCount;
        private List<ParticipantDto> result;
        private Integer total;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    public static class ParticipantDto {
        private String userName;
        private String dong;
        private String ho;
        private LocalDateTime participatedAt;
        private Integer checkedCount;
        /** 그 세대가 종료된 이벤트에 참여한 횟수 */
        private Integer totalParticipationCount;
        /** % = 총 참여 횟수 ÷ 종료된 이벤트 수 */
        private Integer participationRate;
    }
}
