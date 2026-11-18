package com.companywe.communitydr.api.jwt;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class JwtPrincipal {
    private String userUuid;
    private String userId;
    /** 권한 번호 (1 시스템 통합 운영자, 2 건물에너지운영자, 3 참여자) */
    private Long permissionId;
}
