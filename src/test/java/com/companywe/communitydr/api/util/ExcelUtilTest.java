package com.companywe.communitydr.api.util;

import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** 엑셀 내려받기: 제목 줄 + 내용 */
class ExcelUtilTest {

    @Test
    void 제목_줄과_내용이_그대로_들어간다_숫자는_숫자로_빈_값은_빈_칸으로() throws Exception {
        byte[] file = ExcelUtil.write("참여자 관리",
                List.of("세대주 이름", "동·호수", "누적 적립 크레딧(원)"),
                List.of(Arrays.asList("홍길동", "101동 101호", 4699),
                        Arrays.asList("박지후", "102동 102호", null)));

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(file))) {
            Sheet sheet = workbook.getSheet("참여자 관리");
            assertEquals(2, sheet.getLastRowNum());
            assertEquals("누적 적립 크레딧(원)", sheet.getRow(0).getCell(2).getStringCellValue());
            assertEquals("홍길동", sheet.getRow(1).getCell(0).getStringCellValue());
            assertEquals(4699.0, sheet.getRow(1).getCell(2).getNumericCellValue());
            assertEquals("102동 102호", sheet.getRow(2).getCell(1).getStringCellValue());
            assertEquals("", sheet.getRow(2).getCell(2).getStringCellValue()); // 미가입 세대의 크레딧은 빈 칸
        }
    }
}
