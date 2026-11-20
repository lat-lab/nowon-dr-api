package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

/** 운영자 이벤트 관리 화면 (REQ-15-01) */
public final class AdminEventDto {
    private AdminEventDto() {}

    /** 예정·진행 이벤트와 이벤트 이력(종료·취소) */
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
        /** 다음에 붙을 이벤트 차수 */
        private Long nextEventNo;
        private List<SiteDto> sites;
        /** 알림 대상: 알림을 켠 가입 세대 수 */
        private Integer alarmTargetCount;
    }

    @Getter
    @AllArgsConstructor
    public static class SiteDto {
        private String siteUuid;
        private String siteName;
    }

    /** 이벤트별 참여자 리스트 */
    @Getter
    @Builder
    @AllArgsConstructor
    public static class ParticipantsDto {
        private EventResponseDto event;
        /** 참여 가능 세대 수 (전체 세대 수) */
        private Integer householdCount;
        /** 절전 실천 가이드 항목 수 */
        private Integer guideCount;
        private List<ParticipantDto> result;
        private Integer total;
    }

    @Getter
    @Builder
    @AllArgsConstructor
    public static class ParticipantDto {
        private String householdName;
        private String dong;
        private String ho;
        private LocalDateTime participatedAt;
        /** 실천 확인 (체크한 항목 수) */
        private Integer checkedCount;
        /** 총 참여 횟수: 종료된 이벤트에 참여한 횟수 */
        private Integer totalParticipationCount;
        /** 참여율(%) = 총 참여 횟수 ÷ 종료된 이벤트 수 */
        private Integer participationRate;
    }
}
