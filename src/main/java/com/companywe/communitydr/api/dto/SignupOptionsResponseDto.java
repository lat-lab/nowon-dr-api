package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

/** 가입 화면에 필요한 선택 목록 */
@Getter
@Builder
@AllArgsConstructor
public class SignupOptionsResponseDto {
    private List<SiteDto> sites;
    private List<CodeDto> ageGroups;
    private List<TermsDto> terms;

    @Getter
    @AllArgsConstructor
    public static class SiteDto {
        private String siteUuid;
        private String siteName;
    }

    @Getter
    @AllArgsConstructor
    public static class CodeDto {
        private String code;
        private String name;
    }

    @Getter
    @AllArgsConstructor
    public static class TermsDto {
        private Long termsId;
        private String termsTypeCode;
        private String title;
        private Boolean requiredFlag;
    }
}
