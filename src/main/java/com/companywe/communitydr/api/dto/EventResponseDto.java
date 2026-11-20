package com.companywe.communitydr.api.dto;

import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.service.SettlementCalculator;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.Map;

/** 이벤트(절전 캠페인) 한 건 */
@Getter
@Builder
@AllArgsConstructor
public class EventResponseDto {
    /** 이벤트 차수 */
    private Long eventId;
    private String siteUuid;
    private String siteName;
    private LocalDateTime startDateTime;
    private LocalDateTime endDateTime;
    private Double targetReductionKw;
    private Integer unitPrice;
    /** PLANNED 예정 / RUNNING 진행 / ENDED 종료 / CANCELED 취소 */
    private String eventStatusCode;
    private String eventStatusName;
    /** 기준부하 평균 (kW)과 목표 수요전력 (kW) = 기준부하 − 감축 목표량 */
    private Double cblKw;
    private Double targetDemandKw;
    /** 예정 정산금 (원) = 감축 목표량 × 캠페인 시간 × 단가 */
    private Integer expectedSettlementAmount;
    // 아래는 종료·정산 뒤에 채워진다
    private Double reductionKw;
    private Double reductionKwh;
    private Integer settlementAmount;
    private Integer participantCount;
    private Integer perCredit;
    private String cancelReason;

    public static EventResponseDto of(DrEvent event, Integer participantCount) {
        return of(event, participantCount, null);
    }

    /** @param statusNames 이벤트 상태 코드 → 이름 (없으면 이름을 비운다) */
    public static EventResponseDto of(DrEvent event, Integer participantCount, Map<String, String> statusNames) {
        Double cbl = event.getCblKw();
        Double target = event.getTargetReductionKw();
        return EventResponseDto.builder()
                .eventId(event.getEventId())
                .siteUuid(event.getSite().getSiteUuid().toString())
                .siteName(event.getSite().getSiteName())
                .startDateTime(event.getEventStartDateTime())
                .endDateTime(event.getEventEndDateTime())
                .targetReductionKw(target)
                .unitPrice(event.getUnitPrice())
                .eventStatusCode(event.getEventStatusCode())
                .eventStatusName(statusNames == null ? null : statusNames.get(event.getEventStatusCode()))
                .cblKw(cbl)
                .targetDemandKw(cbl == null || target == null ? null : Math.round((cbl - target) * 10) / 10.0)
                .expectedSettlementAmount(target == null ? null
                        : SettlementCalculator.expectedAmount(target, event.durationHours(), event.getUnitPrice()))
                .reductionKw(event.getReductionKw())
                .reductionKwh(event.getReductionKwh())
                .settlementAmount(event.getSettlementAmount())
                .participantCount(event.getParticipantCount() != null ? event.getParticipantCount() : participantCount)
                .perCredit(event.getPerCredit())
                .cancelReason(event.getCancelReason())
                .build();
    }
}
