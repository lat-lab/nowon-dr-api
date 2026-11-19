package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 절전 캠페인(이벤트). eventId 가 이벤트 차수 */
@Entity
@Getter
@Table(name = "dr_evt")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DrEvent extends BaseEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "evt_id")
    private Long eventId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "site_uuid", nullable = false)
    private Site site;

    @Column(name = "evt_st_dtm", nullable = false)
    private LocalDateTime eventStartDateTime;

    @Column(name = "evt_ed_dtm", nullable = false)
    private LocalDateTime eventEndDateTime;

    @Column(name = "trgt_rdc_kw")
    private Double targetReductionKw;

    @Column(name = "unit_prc", nullable = false)
    private Integer unitPrice;

    @Column(name = "evt_stat_cd", length = 20, nullable = false)
    private String eventStatusCode;

    @Column(name = "cbl_kw")
    private Double cblKw;

    @Column(name = "rdc_kw")
    private Double reductionKw;

    @Column(name = "rdc_kwh")
    private Double reductionKwh;

    @Column(name = "stlm_amt")
    private Integer settlementAmount;

    @Column(name = "prtcp_cnt")
    private Integer participantCount;

    @Column(name = "per_crdt")
    private Integer perCredit;

    @Column(name = "cncl_rsn", length = 200)
    private String cancelReason;

    @Builder
    public DrEvent(Site site, LocalDateTime eventStartDateTime, LocalDateTime eventEndDateTime,
                   Double targetReductionKw, Integer unitPrice, String eventStatusCode) {
        this.site = site;
        this.eventStartDateTime = eventStartDateTime;
        this.eventEndDateTime = eventEndDateTime;
        this.targetReductionKw = targetReductionKw;
        this.unitPrice = unitPrice;
        this.eventStatusCode = eventStatusCode;
    }

    /** 기준부하 평균 (kW) */
    public void updateCblKw(Double cblKw) {
        this.cblKw = cblKw;
    }

    public void cancel(String cancelReason) {
        this.eventStatusCode = "CANCELED";
        this.cancelReason = cancelReason;
    }

    /** 캠페인 시간 (시간 단위). 예: 30분 → 0.5 */
    public double durationHours() {
        return java.time.Duration.between(eventStartDateTime, eventEndDateTime).toMinutes() / 60.0;
    }
}
