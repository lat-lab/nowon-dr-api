package com.companywe.communitydr.api.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
public class EventDispatchRequestDto {
    /** 비우면 운영자의 담당 건물 */
    private String siteUuid;
    /** 15분 단위, 같은 날, 평일 */
    private LocalDateTime startDateTime;
    private LocalDateTime endDateTime;
    private Double targetReductionKw;
    /** 감축 성과금 단가 (원/kW). 비우면 건물 설정의 기본값 */
    private Integer creditPerKw;
}
