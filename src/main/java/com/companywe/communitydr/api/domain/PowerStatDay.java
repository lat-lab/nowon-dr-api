package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/** 전력 일별 집계 */
@Entity
@Getter
@Table(name = "pwr_stat_day")
@IdClass(PowerStatDayPK.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PowerStatDay {

    @Id
    @Column(name = "site_uuid", length = 36)
    private String siteUuid;

    @Id
    @Column(name = "stat_dt")
    private LocalDate statDate;

    @Column(name = "max_dmnd_kw")
    private Double maxDemandKw;

    @Column(name = "min_dmnd_kw")
    private Double minDemandKw;

    @Column(name = "usage_kwh")
    private Double usageKwh;
}
