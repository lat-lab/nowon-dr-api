package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.util.UUID;

/** 동. 기존 section_group 테이블을 읽기만 한다. 태양광·한국전력 같은 설비 묶음도 들어 있다 */
@Entity
@Getter
@Immutable
@Table(name = "section_group")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SectionGroup {

    @Id
    @Column(name = "id")
    private UUID groupUuid;

    @Column(name = "name", length = 100, nullable = false)
    private String groupName;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "place_id")
    private Site site;

    /** 설비 묶음은 false */
    @Column(name = "is_building")
    private Boolean buildingFlag;
}
