package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Entity
@Getter
@Table(name = "dr_event_participant_guide")
@IdClass(DrEventParticipationGuidePK.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DrEventParticipationGuide {

    @Id
    @Column(name = "participant_id")
    private Long participationId;

    @Id
    @Column(name = "guide_id")
    private Long guideId;

    @Column(name = "checked_at")
    private LocalDateTime checkDateTime;

    public DrEventParticipationGuide(Long participationId, Long guideId) {
        this.participationId = participationId;
        this.guideId = guideId;
        this.checkDateTime = LocalDateTime.now();
    }
}
