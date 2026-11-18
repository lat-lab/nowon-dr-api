package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;

/** 약관 내용 */
@Getter
@Builder
@AllArgsConstructor
public class TermsResponseDto {
    private Long termsId;
    private String termsTypeCode;
    private String title;
    private String content;
    private String termsVersion;
    private LocalDate applyDate;
}
