package com.companywe.communitydr.api.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 회원 탈퇴 요청. pwd 는 MD5 hex (카카오 가입자는 비워 둔다) */
@Getter
@Setter
@NoArgsConstructor
public class WithdrawRequestDto {
    private String pwd;
}
