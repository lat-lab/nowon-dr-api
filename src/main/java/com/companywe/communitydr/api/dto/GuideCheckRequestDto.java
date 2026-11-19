package com.companywe.communitydr.api.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** 절전 실천 가이드 체크 요청 */
@Getter
@Setter
@NoArgsConstructor
public class GuideCheckRequestDto {
    private Boolean checked;
}
