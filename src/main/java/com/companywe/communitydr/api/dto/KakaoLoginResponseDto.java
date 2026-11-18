package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/** 카카오 로그인 결과. 가입된 계정이면 토큰, 아니면 가입용 임시 토큰과 카카오에서 받은 정보 */
@Getter
@Builder
@AllArgsConstructor
public class KakaoLoginResponseDto {
    private Boolean registered;
    private String accessToken;
    private String refreshToken;
    private String signupToken;
    private ProfileDto profile;

    @Getter
    @AllArgsConstructor
    public static class ProfileDto {
        private String userName;
        private String mobileNumber;
        private String email;
        private String nickName;
    }
}
