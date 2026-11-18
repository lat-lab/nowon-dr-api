package com.companywe.communitydr.api.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 비밀번호 변경 요청. 둘 다 MD5 hex */
@Getter
@Setter
@NoArgsConstructor
public class PasswordChangeRequestDto {
    private String currentPwd;
    private String newPwd;
}
