package com.companywe.communitydr.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/** 명단과 맞으면 바로 승인(APPROVED), 아니면 확인 중(PENDING). 토큰은 카카오 가입만 주고 이메일 가입은 따로 로그인한다 */
@Getter
@Builder
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class SignupResponseDto {
    private String accessToken;
    private String refreshToken;
    private String statusCode;
    private String joinRouteCode;
}
