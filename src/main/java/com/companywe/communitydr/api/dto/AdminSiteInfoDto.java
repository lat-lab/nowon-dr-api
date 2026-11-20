package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

/** 운영자 기타 화면 (REQ-17-01): 건물 기본 정보와 문의 */
@Getter
@Builder
@AllArgsConstructor
public class AdminSiteInfoDto {
    private String siteName;
    private String address;
    /** 대상 세대 수 (거주자 명단의 세대 수) */
    private Integer householdCount;
    /** 건물에너지운영자 */
    private List<ManagerDto> managers;
    /** 문의 (시스템 통합 운영자 연락 정보) */
    private String inquiryName;
    private String inquiryTel;
    private String inquiryEmail;

    @Getter
    @AllArgsConstructor
    public static class ManagerDto {
        private String userName;
        private String mobileNumber;
    }
}
