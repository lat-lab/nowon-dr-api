package com.companywe.communitydr.api.domain;

import com.companywe.communitydr.api.constant.CommCd;
import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Duration;
import java.time.LocalDateTime;

/** 절전 캠페인. eventId 가 차수 */
@Entity
@Getter
@Table(name = "dr_event")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DrEvent extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long eventId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "place_id", nullable = false)
    private Site site;

    @Column(name = "start_at", nullable = false)
    private LocalDateTime eventStartDateTime;

    @Column(name = "end_at", nullable = false)
    private LocalDateTime eventEndDateTime;

    @Column(name = "status", length = 20, nullable = false)
    private String eventStatusCode;

    @Column(name = "target_kw")
    private Double targetReductionKw;

    /** 감축 성과금 단가 (원/kW). 단지 전체 감축량에 곱해 참여 세대가 똑같이 나눈다 */
    @Column(name = "credit_per_kw")
    private Integer creditPerKw;

    /** 예정 알림 시각 = 시작 1시간 전 */
    @Column(name = "notify_at")
    private LocalDateTime notifyDateTime;

    /** 참여 마감 = 종료 − 캠페인 시간의 절반 */
    @Column(name = "join_close_at")
    private LocalDateTime joinCloseDateTime;

    /** 시작 직전 1시간의 5분 값 평균 */
    @Column(name = "baseline_kw")
    private Double baselineKw;

    /** 캠페인 동안의 평균 */
    @Column(name = "actual_kw")
    private Double actualKw;

    /** 기준값 − 실제 (0 미만은 0) */
    @Column(name = "reduction_kw")
    private Double reductionKw;

    /** 감축량 ≥ 목표량 */
    @Column(name = "goal_achieved")
    private Boolean goalAchieved;

    @Column(name = "settle_status", length = 20)
    private String settleStatusCode;

    @Column(name = "settled_at")
    private LocalDateTime settledDateTime;

    /** 참여 세대 수 */
    @Column(name = "participant_count")
    private Integer participantCount;

    @Column(name = "cancel_reason", length = 200)
    private String cancelReason;

    @Builder
    public DrEvent(Site site, LocalDateTime eventStartDateTime, LocalDateTime eventEndDateTime,
                   Double targetReductionKw, Integer creditPerKw, String eventStatusCode) {
        this.site = site;
        this.eventStartDateTime = eventStartDateTime;
        this.eventEndDateTime = eventEndDateTime;
        this.targetReductionKw = targetReductionKw;
        this.creditPerKw = creditPerKw;
        this.eventStatusCode = eventStatusCode;
        this.notifyDateTime = eventStartDateTime.minusHours(1);
        this.joinCloseDateTime = eventEndDateTime.minus(Duration.between(eventStartDateTime, eventEndDateTime).dividedBy(2));
        this.settleStatusCode = CommCd.SettleStat.WAITING;
    }

    public void updateBaselineKw(Double baselineKw) {
        this.baselineKw = baselineKw;
    }

    public void cancel(String cancelReason) {
        this.eventStatusCode = CommCd.EvtStat.CANCELED;
        this.cancelReason = cancelReason;
    }

    public long durationMinutes() {
        return Duration.between(eventStartDateTime, eventEndDateTime).toMinutes();
    }

    public double durationHours() {
        return durationMinutes() / 60.0;
    }

    public boolean isJoinableAt(LocalDateTime now) {
        return !now.isBefore(notifyDateTime) && now.isBefore(joinCloseDateTime);
    }
}
