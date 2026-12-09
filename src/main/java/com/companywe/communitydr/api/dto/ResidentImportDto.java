package com.companywe.communitydr.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDate;
import java.util.List;

/** 사전 등록 명단 엑셀 올리기 결과 (미리보기와 저장이 같은 모양) */
@Getter
@Builder
@AllArgsConstructor
public class ResidentImportDto {
    private Boolean saved;
    /** 파일 자체를 읽지 못한 이유. 있으면 rows 는 비어 있다 */
    private String fileError;
    private Integer total;
    private Integer addCount;
    private Integer updateCount;
    private Integer duplicateCount;
    private Integer errorCount;
    private List<RowDto> rows;

    @Getter
    @AllArgsConstructor
    public static class RowDto {
        /** 제목 줄이 1 */
        private Integer rowNo;
        private String dong;
        private String ho;
        private String residentName;
        private LocalDate birthDate;
        private String mobileNumber;
        private LocalDate consentDate;
        private String householdRoleCode;
        private String receiptMethodCode;
        /** ADD 추가 / UPDATE 구분·접수방법 고침 / DUPLICATE 이미 있음 / ERROR 오류 */
        private String result;
        private String message;
    }
}
