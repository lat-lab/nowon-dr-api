package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

/** 가입 화면의 동·호수 선택 목록 (이름·전화번호는 내보내지 않는다) */
@Getter
@Builder
@AllArgsConstructor
public class HouseholdOptionsResponseDto {
    private List<DongDto> dongs;

    @Getter
    @AllArgsConstructor
    public static class DongDto {
        private String dong;
        private List<String> hos;
    }
}
