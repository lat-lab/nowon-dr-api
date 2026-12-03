package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

/** 누진 요금표 (한전 주택용 저압) */
@Entity
@Getter
@Table(name = "dr_progressive_rate")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProgressiveRate {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long rateId;

    @Column(name = "season", length = 20, nullable = false)
    private String seasonCode;

    @Column(name = "tier_no", nullable = false)
    private Integer tierNo;

    @Column(name = "start_kwh", nullable = false)
    private Integer startKwh;

    @Column(name = "end_kwh")
    private Integer endKwh;

    @Column(name = "base_charge", nullable = false)
    private Integer baseCharge;

    @Column(name = "unit_price", nullable = false)
    private Double unitPrice;

    @Column(name = "apply_start_date", nullable = false)
    private LocalDate applyStartDate;
}
