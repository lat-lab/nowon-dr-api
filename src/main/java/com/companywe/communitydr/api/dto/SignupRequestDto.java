package com.companywe.communitydr.api.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/** 회원가입 요청. pwd 는 MD5 hex */
@Getter
@Setter
@NoArgsConstructor
public class SignupRequestDto {
    private String userName;
    private String userId;
    private String mobileNumber;
    private String pwd;
    private String siteUuid;
    private String dong;
    private String ho;
    private String ageGroupCode;
    private List<Long> agreedTermsIds;
}
