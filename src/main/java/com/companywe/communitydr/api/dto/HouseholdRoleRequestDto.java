package com.companywe.communitydr.api.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class HouseholdRoleRequestDto {
    /** HEAD 세대주 / MEMBER 세대원 */
    private String householdRoleCode;
}
