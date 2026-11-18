package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/** 로그인 사용자 정보. 운영자는 dong·ho 가 없다 */
@Getter
@Builder
@AllArgsConstructor
public class UserInfoResponseDto {
    private String userUuid;
    private String userId;
    private String userName;
    private Long permissionId;
    private String permissionName;
    private String loginTypeCode;
    private Boolean notiUseFlag;
    private String siteUuid;
    private String siteName;
    private String dong;
    private String ho;
}
