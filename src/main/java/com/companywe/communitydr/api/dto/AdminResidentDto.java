package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;

@Getter
@Builder
@AllArgsConstructor
public class AdminResidentDto {
    private Long residentId;
    private String dong;
    private String ho;
    private String residentName;
    private LocalDate birthDate;
    private String mobileNumber;
    private LocalDate consentDate;
    private String householdRoleCode;
    private String receiptMethodCode;
    private Boolean joined;
    /** 가입하지 않았으면 null */
    private String userUuid;
    private String userId;
}
