package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDateTime;

/** 나오 최대수요계측기. 기존 thing 과 별개인 dr_meter 테이블 */
@Entity
@Getter
@Table(name = "dr_meter")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Meter extends BaseTimeEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long meterId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "place_id", nullable = false)
    private Site site;

    /** 나오 장비번호 */
    @Column(name = "meter_no", length = 20, unique = true, nullable = false)
    private String meterNo;

    @Column(name = "name", length = 50)
    private String meterName;

    /** 수집 여부 */
    @Column(name = "is_active", nullable = false)
    @ColumnDefault("true")
    private Boolean activeFlag;

    @Column(name = "last_data_at")
    private LocalDateTime lastDataDateTime;

    @Builder
    public Meter(Site site, String meterNo, String meterName) {
        this.site = site;
        this.meterNo = meterNo;
        this.meterName = meterName;
        this.activeFlag = true;
    }
}
