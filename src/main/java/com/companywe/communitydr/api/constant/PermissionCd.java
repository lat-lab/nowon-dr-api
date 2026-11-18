package com.companywe.communitydr.api.constant;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public enum PermissionCd {
    SYSTEM_ADMIN(1L),   // 시스템 통합 운영자
    BUILDING_ADMIN(2L), // 건물에너지운영자
    MEMBER(3L);         // 참여자(세대주)

    private Long id;
}
