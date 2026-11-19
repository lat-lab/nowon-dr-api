package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/** 참여자 설정 화면 (REQ-04-01) */
@Getter
@Builder
@AllArgsConstructor
public class SettingsResponseDto {
    /** 로그인 사용자 정보: "101동 101호 홍길동님" */
    private String userName;
    private String dong;
    private String ho;
    private String siteName;
    /** 알림 설정 */
    private Boolean notiUseFlag;
    /** 문의 정보 */
    private String inquiryName;
    private String inquiryTel;
    /** EMAIL / KAKAO (카카오 가입자는 비밀번호가 없다) */
    private String loginTypeCode;
}
