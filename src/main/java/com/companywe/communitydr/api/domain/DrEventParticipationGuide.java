package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 실천 항목 체크 */
@Entity
@Getter
@Table(name = "dr_evt_prtcp_guide")
@IdClass(DrEventParticipationGuidePK.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DrEventParticipationGuide {

    @Id
    @Column(name = "prtcp_id")
    private Long participationId;

    @Id
    @Column(name = "guide_id")
    private Long guideId;

    @Column(name = "chk_dtm")
    private LocalDateTime checkDateTime;

    public DrEventParticipationGuide(Long participationId, Long guideId) {
        this.participationId = participationId;
        this.guideId = guideId;
        this.checkDateTime = LocalDateTime.now();
    }
}
