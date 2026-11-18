package com.companywe.communitydr.api.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 로그인 요청. pwd 는 MD5 hex, loginType 은 APP(참여자 화면) 또는 ADMIN(운영자 화면) */
@Getter
@Setter
@NoArgsConstructor
public class LoginRequestDto {
    private String userId;
    private String pwd;
    private String loginType;
}
