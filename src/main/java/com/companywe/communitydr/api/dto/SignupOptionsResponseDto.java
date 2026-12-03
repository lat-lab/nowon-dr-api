package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
@AllArgsConstructor
public class SignupOptionsResponseDto {
    private List<SiteDto> sites;
    private List<TermsDto> terms;

    @Getter
    @AllArgsConstructor
    public static class SiteDto {
        private String siteUuid;
        private String siteName;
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
