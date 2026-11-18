package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/** 비밀번호 초기화 결과. 임시 비밀번호는 이 응답에서 한 번만 볼 수 있다 */
@Getter
@Builder
@AllArgsConstructor
public class ResetPasswordResponseDto {
    private String tempPassword;
}
