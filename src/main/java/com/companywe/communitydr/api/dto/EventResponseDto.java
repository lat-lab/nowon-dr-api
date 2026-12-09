package com.companywe.communitydr.api.dto;

import com.companywe.communitydr.api.domain.DrEvent;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;
import java.util.Map;

@Getter
@Builder(toBuilder = true)
@AllArgsConstructor
public class EventResponseDto {
    private Long eventId;
    private String siteUuid;
    private String siteName;
    private LocalDateTime startDateTime;
    private LocalDateTime endDateTime;
    private Double targetReductionKw;
    /** 감축 성과금 단가 (원/kW) */
    private Integer creditPerKw;
    private String eventStatusCode;
    private String eventStatusName;
    /** 예정 알림 시각 = 참여 시작 */
    private LocalDateTime notifyDateTime;
    private LocalDateTime joinCloseDateTime;
    /** 시작 뒤에 채워진다. 목표 수요전력 = 기준값 − 감축 목표량 */
    private Double baselineKw;
    private Double targetDemandKw;
    // 아래는 정산 뒤에 채워진다
    private Double actualKw;
    private Double reductionKw;
    private Boolean goalAchieved;
    /** 정산 전이라 기준값·감축량·목표 달성이 예상 값이면 true */
    private Boolean estimated;
    private String settleStatusCode;
    private LocalDateTime settledDateTime;
    private Integer participantCount;
    private String cancelReason;
    /** 감축 독려 알림을 이미 보냈는지 (운영자 화면의 진행 중 이벤트에만 채운다) */
    private Boolean urgeSent;

    public static EventResponseDto of(DrEvent event, Integer participantCount) {
        return of(event, participantCount, null);
    }

    public static EventResponseDto of(DrEvent event, Integer participantCount, Map<String, String> statusNames) {
        Double baseline = event.getBaselineKw();
        Double target = event.getTargetReductionKw();
        return EventResponseDto.builder()
                .eventId(event.getEventId())
                .siteUuid(event.getSite().getSiteUuid().toString())
                .siteName(event.getSite().getSiteName())
                .startDateTime(event.getEventStartDateTime())
                .endDateTime(event.getEventEndDateTime())
                .targetReductionKw(target)
                .creditPerKw(event.getCreditPerKw())
                .eventStatusCode(event.getEventStatusCode())
                .eventStatusName(statusNames == null ? null : statusNames.get(event.getEventStatusCode()))
                .notifyDateTime(event.getNotifyDateTime())
                .joinCloseDateTime(event.getJoinCloseDateTime())
                .baselineKw(baseline)
                .targetDemandKw(baseline == null || target == null ? null : Math.round((baseline - target) * 100) / 100.0)
                .actualKw(event.getActualKw())
                .reductionKw(event.getReductionKw())
                .goalAchieved(event.getGoalAchieved())
                .settleStatusCode(event.getSettleStatusCode())
                .settledDateTime(event.getSettledDateTime())
                .participantCount(event.getParticipantCount() != null ? event.getParticipantCount() : participantCount)
                .cancelReason(event.getCancelReason())
                .build();
    }

    /** 정산 전 예상 값을 채운다. 정산 때 다시 계산하므로 기준값도 예상 값으로 바꾼다 */
    public EventResponseDto withEstimate(Double baselineKw, Double actualKw, Double reductionKw, Boolean goalAchieved) {
        return toBuilder()
                .baselineKw(baselineKw)
                .actualKw(actualKw)
                .reductionKw(reductionKw)
                .goalAchieved(goalAchieved)
                .estimated(true)
                .build();
    }

    public EventResponseDto withUrgeSent(boolean urgeSent) {
        return toBuilder().urgeSent(urgeSent).build();
    }
}
