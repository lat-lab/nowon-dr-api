package com.companywe.communitydr.api.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

/** pwd 는 MD5 hex */
@Getter
@Setter
@NoArgsConstructor
public class SignupRequestDto {
    private String userName;
    private String userId;
    private String mobileNumber;
    private String pwd;
    private String siteUuid;
    private String dong;
    private String ho;
    /** "2001-03-15" 형식 */
    private String birthDate;
    /** HEAD 세대주 / MEMBER 세대원 */
    private String householdRoleCode;
    private List<Long> agreedTermsIds;
}
