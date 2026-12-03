package com.companywe.communitydr.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
@AllArgsConstructor
public class MainResponseDto {
    private String siteUuid;
    private String siteName;
    private String sponsorText;
    private Integer householdCount;
    private PowerStatusDto power;
    private CampaignStatusDto campaign;
    /** 운영자 메인에만 준다 (참여자에게는 내보내지 않는다) */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private AdminCreditDto.TotalDto credit;
}
