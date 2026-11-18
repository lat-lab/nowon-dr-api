package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;

@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EqualsAndHashCode
public class DrEventParticipationGuidePK implements Serializable {
    private Long participationId;
    private Long guideId;
}
