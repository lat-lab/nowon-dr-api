package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** (캠페인, 세대)가 겹치지 않아 세대당 1명만 참여된다 */
@Entity
@Getter
@Table(name = "dr_event_participant")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DrEventParticipation {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long participationId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "event_id", nullable = false)
    private DrEvent event;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "section_id", nullable = false)
    private Section section;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private Users user;

    @Column(name = "joined_at", nullable = false)
    private LocalDateTime participationDateTime;

    /** 참여할 때 보여 준 예상 크레딧 (원) */
    @Column(name = "expected_credit")
    private Integer estimatedCredit;

    @Builder
    public DrEventParticipation(DrEvent event, Section section, Users user, LocalDateTime participationDateTime) {
        this.event = event;
        this.section = section;
        this.user = user;
        this.participationDateTime = participationDateTime;
    }

    public void updateEstimatedCredit(Integer estimatedCredit) {
        this.estimatedCredit = estimatedCredit;
    }
}
