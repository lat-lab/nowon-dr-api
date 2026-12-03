package com.companywe.communitydr.api.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

/** 수정할 때 dong·ho 를 둘 다 비우면 세대는 그대로 둔다 */
@Getter
@Setter
@NoArgsConstructor
public class ResidentRequestDto {
    private String dong;
    private String ho;
    private String residentName;
    private LocalDate birthDate;
    private String mobileNumber;
    /** 없어도 된다 */
    private LocalDate consentDate;
}
