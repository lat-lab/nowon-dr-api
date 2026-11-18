package com.companywe.communitydr.api.jwt;

import lombok.AllArgsConstructor;
import lombok.Getter;

@Getter
@AllArgsConstructor
public class JwtPrincipal {
    private String userUuid;
    private String userId;
}
