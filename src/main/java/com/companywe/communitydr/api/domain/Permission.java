package com.companywe.communitydr.api.domain;

import jakarta.persistence.*;
import lombok.*;

/** 권한 (1 시스템 통합 운영자, 2 건물에너지운영자, 3 참여자) */
@Entity
@Getter
@Table(name = "permission")
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Permission extends BaseTimeEntity {

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "p_id")
    private Long permissionId;

    @Column(name = "p_nm", length = 20, unique = true)
    private String permissionName;
}
