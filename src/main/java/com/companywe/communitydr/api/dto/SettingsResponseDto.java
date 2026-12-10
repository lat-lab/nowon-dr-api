package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/** 참여자 설정 화면 (REQ-04-01) */
@Getter
@Builder
@AllArgsConstructor
public class SettingsResponseDto {
    private String userName;
    private String dong;
    private String ho;
    private String siteName;
    /** HEAD 세대주 / MEMBER 세대원. 구분을 받기 전에 가입했으면 null */
    private String householdRoleCode;
    private Boolean notiUseFlag;
    private String inquiryName;
    private String inquiryEmail;
    /** 카카오 가입자는 비밀번호가 없다 */
    private String loginTypeCode;
}
