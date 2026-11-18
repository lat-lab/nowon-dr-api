package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

import java.io.Serializable;
import java.time.LocalDate;

@Getter
@AllArgsConstructor
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@EqualsAndHashCode
public class PowerStatDayPK implements Serializable {
    private String siteUuid;
    private LocalDate statDate;
}
