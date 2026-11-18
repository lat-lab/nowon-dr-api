package com.companywe.communitydr.api.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 카카오 로그인 요청. code 는 카카오가 돌려준 인가 코드 */
@Getter
@Setter
@NoArgsConstructor
public class KakaoLoginRequestDto {
    private String code;
}
