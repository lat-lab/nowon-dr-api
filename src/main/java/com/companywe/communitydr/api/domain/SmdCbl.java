package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 기준부하(CBL) 1분 (kW). 월 파티션 */
@Entity
@Getter
@Table(name = "smd_cbl")
@IdClass(SmdPK.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SmdCbl {

    @Id
    @Column(name = "device_id", length = 20, nullable = false)
    private String deviceId;

    @Id
    @Column(name = "timestamp", nullable = false)
    private LocalDateTime timestamp;

    @Column(name = "site_uuid", length = 36)
    private String siteUuid;

    @Column(name = "evt_id")
    private Long eventId;

    @Column(name = "value", nullable = false)
    private Double value;
}
