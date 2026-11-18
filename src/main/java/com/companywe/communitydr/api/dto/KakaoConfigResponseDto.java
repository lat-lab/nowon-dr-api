package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/** 카카오 로그인 사용 가능 여부 */
@Getter
@Builder
@AllArgsConstructor
public class KakaoConfigResponseDto {
    private Boolean enabled;
    private String authorizeUrl;
}
