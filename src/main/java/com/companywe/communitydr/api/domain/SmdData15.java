package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 수요전력 15분 (kW). timestamp 는 구간 시작 시각. 월 파티션 */
@Entity
@Getter
@Table(name = "smd_data_15")
@IdClass(SmdPK.class)
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SmdData15 {

    @Id
    @Column(name = "device_id", length = 20, nullable = false)
    private String deviceId;

    @Id
    @Column(name = "timestamp", nullable = false)
    private LocalDateTime timestamp;

    @Column(name = "site_uuid", length = 36)
    private String siteUuid;

    @Column(name = "value", nullable = false)
    private Double value;
}
