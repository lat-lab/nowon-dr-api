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
        private Long eventId;
        private LocalDateTime eventStartDateTime;
        private LocalDateTime eventEndDateTime;
        private String alarmTypeCode;
        private String alarmTypeName;
        private String channelCode;
        private String channelName;
        private Integer targetCount;
        private Integer successCount;
        private Integer failCount;
        private String remark;

        public void setNames(String alarmTypeName, String channelName) {
            this.alarmTypeName = alarmTypeName;
            this.channelName = channelName;
        }
    }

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
