package com.companywe.communitydr.api.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** 수동 발령 요청. 이벤트 차수는 자동으로 붙는다 */
@Getter
@Setter
@NoArgsConstructor
public class EventDispatchRequestDto {
    /** 이벤트 건물. 비우면 운영자의 담당 건물 */
    private String siteUuid;
    /** 시작·종료 시각 (15분 단위, 같은 날, 평일). 예: 2026-11-19T13:00:00 */
    private LocalDateTime startDateTime;
    private LocalDateTime endDateTime;
    /** 감축 목표량 (kW). 화면 표시에만 쓴다 */
    private Double targetReductionKw;
    /** 1kWh당 단가 (원) */
    private Integer unitPrice;
}
