package com.companywe.communitydr.api.kakao;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 카카오에서 받는 정보 (정보 수집 동의 항목) */
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class KakaoProfile {
    /** 카카오 회원번호 */
    private String kakaoId;
    private String userName;
    private String email;
    private String mobileNumber;
    private String nickName;
}
