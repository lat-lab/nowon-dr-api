package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.ColumnDefault;

@Entity
@Getter
@Table(name = "dr_guide")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class DrGuide {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long guideId;

    @Column(name = "name", length = 50, nullable = false)
    private String guideName;

    @Column(name = "description", length = 200)
    private String guideDesc;

    @Column(name = "sort_index")
    private Integer sortIndex;

    @Column(name = "enabled", nullable = false)
    @ColumnDefault("true")
    private Boolean useFlag;
}
