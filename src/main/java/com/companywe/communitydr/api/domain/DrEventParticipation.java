package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 캠페인 참여 (참여하기를 누른 사람) */
@Entity
@Getter
@Table(name = "dr_evt_prtcp")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DrEventParticipation {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "prtcp_id")
    private Long participationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "evt_id", nullable = false)
    private DrEvent event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_uuid", nullable = false)
    private Users user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "hshld_id")
    private Household household;

    @Column(name = "prtcp_dtm", nullable = false)
    private LocalDateTime participationDateTime;

    @Column(name = "est_crdt")
    private Integer estimatedCredit;

    @Builder
    public DrEventParticipation(DrEvent event, Users user, Household household, LocalDateTime participationDateTime) {
        this.event = event;
        this.user = user;
        this.household = household;
        this.participationDateTime = participationDateTime;
    }

    public void updateEstimatedCredit(Integer estimatedCredit) {
        this.estimatedCredit = estimatedCredit;
    }
}
