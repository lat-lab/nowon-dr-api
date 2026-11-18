package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.ColumnDefault;

/** 절전 실천 가이드 항목 */
@Entity
@Getter
@Table(name = "dr_guide")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DrGuide {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "guide_id")
    private Long guideId;

    @Column(name = "guide_nm", length = 50, nullable = false)
    private String guideName;

    @Column(name = "guide_desc", length = 200)
    private String guideDesc;

    @Column(name = "sort_index")
    private Integer sortIndex;

    @Column(name = "use_fl", nullable = false)
    @ColumnDefault("true")
    private Boolean useFlag;
}
