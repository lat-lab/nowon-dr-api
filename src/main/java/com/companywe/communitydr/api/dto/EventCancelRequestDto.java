package com.companywe.communitydr.api.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 발령 취소 요청 */
@Getter
@Setter
@NoArgsConstructor
public class EventCancelRequestDto {
    private String cancelReason;
}
