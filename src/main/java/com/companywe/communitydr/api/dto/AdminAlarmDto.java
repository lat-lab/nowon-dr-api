package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.List;

/** 운영자 알람 관리 (REQ-16-01): 이벤트 알람 발송 이력 */
public final class AdminAlarmDto {
    private AdminAlarmDto() {}

    @Getter
    @Builder
    @AllArgsConstructor
    public static class ItemDto {
        private Long alarmId;
        private LocalDateTime sendDateTime;
        /** 이벤트 차수와 이벤트 일시 */
        private Long eventId;
        private LocalDateTime eventStartDateTime;
        private LocalDateTime eventEndDateTime;
        /** PLANNED 이벤트 예정 / START 이벤트 시작 / END 이벤트 종료 / CANCEL 이벤트 취소 */
        private String alarmTypeCode;
        private String alarmTypeName;
        /** KAKAO 카카오톡 / SMS 문자 */
        private String channelCode;
        private String channelName;
        /** 수신 대상 세대 수, 성공·실패 건수 */
        private Integer targetCount;
        private Integer successCount;
        private Integer failCount;
        private String remark;

        public void setNames(String alarmTypeName, String channelName) {
            this.alarmTypeName = alarmTypeName;
            this.channelName = channelName;
        }
    }

    /** 조회 조건에 쓰는 선택 항목 */
    @Getter
    @AllArgsConstructor
    public static class OptionsDto {
        private List<CodeDto> alarmTypes;
        private List<CodeDto> channels;
    }

    @Getter
    @AllArgsConstructor
    public static class CodeDto {
        private String code;
        private String name;
    }
}
