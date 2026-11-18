package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;

/** 누진 요금표 (한전 주택용 저압) */
@Entity
@Getter
@Table(name = "prgsv_rate")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProgressiveRate {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "rate_id")
    private Long rateId;

    @Column(name = "season_cd", length = 20, nullable = false)
    private String seasonCode;

    @Column(name = "tier_no", nullable = false)
    private Integer tierNo;

    @Column(name = "st_kwh", nullable = false)
    private Integer startKwh;

    @Column(name = "ed_kwh")
    private Integer endKwh;

    @Column(name = "base_chrg", nullable = false)
    private Integer baseCharge;

    @Column(name = "unit_prc", nullable = false)
    private Double unitPrice;

    @Column(name = "apply_st_dt", nullable = false)
    private LocalDate applyStartDate;
}
