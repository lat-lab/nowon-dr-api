package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.dto.TokenResponseDto;
import com.companywe.communitydr.api.jwt.JwtPrincipal;
import com.companywe.communitydr.api.jwt.JwtUtil;
import com.companywe.communitydr.api.jwt.UserAuthentication;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/** 로그인 토큰 발급. 로그인, 재발급, 카카오 로그인이 같이 쓴다. */
@Component
@RequiredArgsConstructor
public class TokenService {
    private final JwtUtil jwtUtil;

    public TokenResponseDto issue(Users user) {
        String userUuid = user.getUserUuid().toString();
        JwtPrincipal principal = new JwtPrincipal(userUuid, user.getUserId(), user.getPermission().getPermissionId());
        UserAuthentication authentication = new UserAuthentication(principal, null);

        return TokenResponseDto.builder()
                .accessToken(jwtUtil.createToken(authentication, userUuid))
                .refreshToken(jwtUtil.createRefreshToken(authentication, userUuid))
                .build();
    }

    public void revoke(Users user) {
        jwtUtil.deleteToken(user.getUserUuid());
    }
}
