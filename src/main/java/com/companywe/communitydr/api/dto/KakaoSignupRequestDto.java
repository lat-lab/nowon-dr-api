package com.companywe.communitydr.api.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/** 카카오 가입 요청 */
@Getter
@Setter
@NoArgsConstructor
public class KakaoSignupRequestDto {
    private String signupToken;
    private String siteUuid;
    private String dong;
    private String ho;
    private String ageGroupCode;
    private List<Long> agreedTermsIds;
}
