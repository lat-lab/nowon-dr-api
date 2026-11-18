package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 유연자원 현황 (HEATPUMP 히트펌프 / EV 전기차). 월 파티션 */
@Entity
@Getter
@Table(name = "flex_rsrc_stat")
@IdClass(FlexResourceStatPK.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class FlexResourceStat {

    @Id
    @Column(name = "site_uuid", length = 36)
    private String siteUuid;

    @Id
    @Column(name = "rsrc_typ_cd", length = 20)
    private String resourceTypeCode;

    @Id
    @Column(name = "stat_dtm")
    private LocalDateTime statDateTime;

    @Column(name = "avail_kw")
    private Double availableKw;

    @Column(name = "avail_kwh")
    private Double availableKwh;
}
