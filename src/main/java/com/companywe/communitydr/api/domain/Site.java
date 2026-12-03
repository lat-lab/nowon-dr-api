package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.Immutable;

import java.util.UUID;

/** 건물. 기존 BEMS TP 플랫폼의 place 테이블을 읽기만 한다. DR 에 나오는 건물은 dr_place_config 에 줄이 있는 곳이다 */
@Entity
@Getter
@Immutable
@Table(name = "place")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Site {

    @Id
    @Column(name = "id")
    private UUID siteUuid;

    @Column(name = "name", length = 100, nullable = false)
    private String siteName;

    @Column(name = "address", length = 100)
    private String address;

    @Column(name = "address2", length = 100)
    private String address2;
}
