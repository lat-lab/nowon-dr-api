package com.companywe.communitydr.api.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

/** 메인 화면 조회 결과: 전력 현황 + 절전 캠페인 상태 */
@Getter
@Builder
@AllArgsConstructor
public class MainResponseDto {
    private String siteUuid;
    private String siteName;
    /** 후원 문구 */
    private String sponsorText;
    /** 참여 가능 세대 수 (전체 세대 수) */
    private Integer householdCount;
    private PowerStatusDto power;
    private CampaignStatusDto campaign;
    /** 운영자 메인: 누적 지급 크레딧, 정산 예정 크레딧 (참여자에게는 내보내지 않는다) */
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private AdminCreditDto.TotalDto credit;
}
