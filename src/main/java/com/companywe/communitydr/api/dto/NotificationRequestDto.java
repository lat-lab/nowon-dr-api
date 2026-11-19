package com.companywe.communitydr.api.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 알림 설정 변경 요청 */
@Getter
@Setter
@NoArgsConstructor
public class NotificationRequestDto {
    private Boolean notiUseFlag;
}
