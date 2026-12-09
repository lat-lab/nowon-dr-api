package com.companywe.communitydr.api.util;

import com.companywe.communitydr.api.util.ResidentExcelReader.ResidentRow;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ResidentExcelReaderTest {

    private static byte[] excel(List<String> headers, Object[]... rows) throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet();
            Row header = sheet.createRow(0);
            for (int c = 0; c < headers.size(); c++) header.createCell(c).setCellValue(headers.get(c));
            var dateStyle = workbook.createCellStyle();
            dateStyle.setDataFormat(workbook.createDataFormat().getFormat("yyyy-mm-dd"));
            for (int r = 0; r < rows.length; r++) {
                Row row = sheet.createRow(r + 1);
                for (int c = 0; c < rows[r].length; c++) {
                    Object value = rows[r][c];
                    if (value == null) continue;
                    var cell = row.createCell(c);
                    if (value instanceof Number n) cell.setCellValue(n.doubleValue());
                    else if (value instanceof LocalDateTime d) { cell.setCellValue(d); cell.setCellStyle(dateStyle); }
                    else cell.setCellValue(value.toString());
                }
            }
            workbook.write(out);
            return out.toByteArray();
        }
    }

    private static List<ResidentRow> read(byte[] file) {
        return ResidentExcelReader.read(new ByteArrayInputStream(file));
    }

    @Test
    void 양식대로_적은_줄을_읽는다() throws IOException {
        List<ResidentRow> rows = read(excel(List.of("동", "호", "이름", "생년월일", "전화번호", "동의일"),
                new Object[]{"101", "201", "김주민", "1985-03-15", "010-1234-5678", "2026-12-05"}));

        assertEquals(1, rows.size());
        ResidentRow row = rows.get(0);
        assertEquals(2, row.rowNo());
        assertEquals("101", row.dong());
        assertEquals("201", row.ho());
        assertEquals("김주민", row.residentName());
        assertEquals(LocalDate.of(1985, 3, 15), row.birthDate());
        assertEquals("01012345678", row.mobileNumber());
        assertEquals(LocalDate.of(2026, 12, 5), row.consentDate());
        assertNull(row.error());
    }

    @Test
    void 엑셀이_숫자와_날짜로_바꾼_값도_읽는다() throws IOException {
        // 전화번호가 숫자 칸이면 앞의 0 이 사라진다
        List<ResidentRow> rows = read(excel(List.of("동", "호", "이름", "생년월일", "전화번호", "동의일"),
                new Object[]{101, 201, "김주민", 19850315, 1012345678L, LocalDateTime.of(2026, 12, 5, 0, 0)},
                new Object[]{101, 202, "이주민", LocalDateTime.of(1990, 1, 2, 0, 0), 1012345679L, null}));

        assertEquals(LocalDate.of(1990, 1, 2), rows.get(1).birthDate());
        assertNull(rows.get(1).error());
        ResidentRow row = rows.get(0);
        assertEquals("101", row.dong());
        assertEquals("201", row.ho());
        assertEquals(LocalDate.of(1985, 3, 15), row.birthDate());
        assertEquals("01012345678", row.mobileNumber());
        assertEquals(LocalDate.of(2026, 12, 5), row.consentDate());
        assertNull(row.error());
    }

    @Test
    void 칸_순서와_제목이_조금_달라도_찾는다() throws IOException {
        List<ResidentRow> rows = read(excel(List.of("성명", "휴대전화", "동", "호수", "정보제공 동의일", "생 년 월 일"),
                new Object[]{"김주민", "01012345678", "101동", "201호", "2026.12.05", "1985.3.15"}));

        ResidentRow row = rows.get(0);
        assertEquals("101", row.dong());
        assertEquals("201", row.ho());
        assertEquals("김주민", row.residentName());
        assertEquals(LocalDate.of(1985, 3, 15), row.birthDate());
        assertEquals(LocalDate.of(2026, 12, 5), row.consentDate());
        assertNull(row.error());
    }

    @Test
    void 빈_줄은_건너뛰고_동의일은_비워도_된다() throws IOException {
        List<ResidentRow> rows = read(excel(List.of("동", "호", "이름", "생년월일", "전화번호"),
                new Object[]{"101", "201", "김주민", "19850315", "01012345678"},
                new Object[]{null, null, null, null, null},
                new Object[]{"101", "202", "이주민", "1990/1/2", "010 9876 5432"}));

        assertEquals(2, rows.size());
        assertEquals(4, rows.get(1).rowNo());
        assertNull(rows.get(0).consentDate());
        assertNull(rows.get(0).error());
        assertEquals(LocalDate.of(1990, 1, 2), rows.get(1).birthDate());
        assertEquals("01098765432", rows.get(1).mobileNumber());
    }

    @Test
    void 형식이_틀린_줄은_사유를_남긴다() throws IOException {
        List<ResidentRow> rows = read(excel(List.of("동", "호", "이름", "생년월일", "전화번호", "동의일"),
                new Object[]{"101", null, "김주민", "1985-03-15", "01012345678", null},
                new Object[]{"101", "201", null, "1985-03-15", "01012345678", null},
                new Object[]{"101", "201", "김주민", "1985-03-15", "02-123-4567", null},
                new Object[]{"101", "201", "김주민", "1985-03-15", "01012345678", "12월 5일"}));

        assertEquals("동·호를 적어 주세요.", rows.get(0).error());
        assertEquals("이름을 적어 주세요.", rows.get(1).error());
        assertEquals("휴대전화 번호를 확인해 주세요.", rows.get(2).error());
        assertTrue(rows.get(3).error().startsWith("동의일"));
    }

    @Test
    void 생년월일이_없거나_틀린_줄은_사유를_남기고_값을_비운다() throws IOException {
        List<ResidentRow> rows = read(excel(List.of("동", "호", "이름", "생년월일", "전화번호"),
                new Object[]{"101", "201", "김주민", null, "01012345678"},
                new Object[]{"101", "201", "김주민", "85년 3월", "01012345678"},
                new Object[]{"101", "201", "김주민", "1985-02-30", "01012345678"},
                new Object[]{"101", "201", "김주민", LocalDate.now().plusDays(1).toString(), "01012345678"},
                new Object[]{"101", "201", "김주민", "1899-12-31", "01012345678"}));

        assertEquals("생년월일을 적어 주세요.", rows.get(0).error());
        assertTrue(rows.get(1).error().startsWith("생년월일을 날짜"));
        // 없는 날짜를 가까운 날짜(2월 28일)로 바꿔 읽지 않는다
        assertTrue(rows.get(2).error().startsWith("생년월일을 날짜"));
        assertEquals("생년월일을 확인해 주세요.", rows.get(3).error());
        assertEquals("생년월일을 확인해 주세요.", rows.get(4).error());
        for (ResidentRow row : rows) assertNull(row.birthDate());
    }

    @Test
    void 생년월일_제목이_없으면_파일_오류다() throws IOException {
        byte[] file = excel(List.of("동", "호", "이름", "전화번호", "동의일"),
                new Object[]{"101", "201", "김주민", "01012345678", null});

        assertThrows(ResidentExcelReader.InvalidFileException.class, () -> read(file));
    }

    @Test
    void 제목_줄이_없으면_파일_오류다() throws IOException {
        byte[] file = excel(List.of("이름", "전화번호"), new Object[]{"김주민", "01012345678"});

        assertThrows(ResidentExcelReader.InvalidFileException.class, () -> read(file));
    }

    @Test
    void 구분과_접수방법을_코드로_읽고_비워도_된다() throws IOException {
        List<ResidentRow> rows = read(excel(List.of("동", "호", "이름", "생년월일", "전화번호", "동의일", "구분", "접수방법"),
                new Object[]{"101", "201", "김주민", "1985-03-15", "01012345678", null, "세대주", "오프라인"},
                new Object[]{"101", "201", "이주민", "1990-01-02", "01012345679", null, " 세대원 ", "온라인(구글 폼)"},
                new Object[]{"101", "202", "박주민", "1990-01-02", "01012345670", null, null, "현장"},
                new Object[]{"101", "203", "최주민", "1990-01-02", "01012345671", null, null, null}));

        assertEquals("HEAD", rows.get(0).householdRoleCode());
        assertEquals("OFFLINE", rows.get(0).receiptMethodCode());
        assertEquals("MEMBER", rows.get(1).householdRoleCode());
        assertEquals("ONLINE", rows.get(1).receiptMethodCode());
        assertNull(rows.get(2).householdRoleCode());
        assertEquals("OFFLINE", rows.get(2).receiptMethodCode());
        assertNull(rows.get(3).householdRoleCode());
        assertNull(rows.get(3).receiptMethodCode());
        for (ResidentRow row : rows) assertNull(row.error());
    }

    @Test
    void 구분과_접수방법을_알_수_없게_적으면_사유를_남긴다() throws IOException {
        List<ResidentRow> rows = read(excel(List.of("동", "호", "이름", "생년월일", "전화번호", "동의일", "구분", "접수방법"),
                new Object[]{"101", "201", "김주민", "1985-03-15", "01012345678", null, "가족", null},
                new Object[]{"101", "201", "이주민", "1990-01-02", "01012345679", null, "세대원", "전화"}));

        assertTrue(rows.get(0).error().startsWith("구분은"));
        assertTrue(rows.get(1).error().startsWith("접수방법은"));
    }

    @Test
    void 구분과_접수방법_칸이_없는_예전_양식도_읽는다() throws IOException {
        List<ResidentRow> rows = read(excel(List.of("동", "호", "이름", "생년월일", "전화번호", "동의일"),
                new Object[]{"101", "201", "김주민", "1985-03-15", "01012345678", "2026-12-05"}));

        assertNull(rows.get(0).error());
        assertNull(rows.get(0).householdRoleCode());
        assertNull(rows.get(0).receiptMethodCode());
    }

    @Test
    void 엑셀이_아니면_파일_오류다() {
        assertThrows(ResidentExcelReader.InvalidFileException.class, () -> read("동,호,이름".getBytes()));
    }

    @Test
    void 내려받는_양식을_그대로_읽을_수_있다() {
        assertEquals(0, read(ResidentExcelReader.template()).size());
    }
}
