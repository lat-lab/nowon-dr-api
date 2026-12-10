package com.companywe.communitydr.api.util;

import com.companywe.communitydr.api.constant.CommCd;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 사전 등록 명단 엑셀 읽기와 양식 만들기. 제목 줄로 칸을 찾으므로 칸 순서는 달라도 되고, 값이 엑셀에서 숫자로 바뀌어 들어와도 읽는다.
 * 형식만 확인하고, 세대가 있는지·이미 명단에 있는지는 부르는 쪽이 확인한다.
 */
public final class ResidentExcelReader {
    public static final int MAX_ROWS = 2000;

    public static final String DONG = "동", HO = "호", NAME = "이름", BIRTH = "생년월일", MOBILE = "전화번호", CONSENT = "동의일",
            ROLE = "구분", RECEIPT = "접수방법";
    private static final List<String> TEMPLATE_HEADERS = List.of(DONG, HO, NAME, BIRTH, MOBILE, CONSENT, ROLE, RECEIPT);
    /** 없는 날짜(2월 30일)는 가까운 날짜로 바꾸지 않고 틀린 값으로 본다 */
    private static final List<DateTimeFormatter> DATE_FORMATS = List.of(
            dateFormat("uuuu-M-d"), dateFormat("uuuu.M.d"), dateFormat("uuuu/M/d"), dateFormat("uuuuMMdd"));

    private ResidentExcelReader() {}

    /** error 가 있으면 형식이 맞지 않는 줄이다 (rowNo 는 제목 줄이 1). 구분·접수방법은 코드 값이고 비워 두면 null */
    public record ResidentRow(int rowNo, String dong, String ho, String residentName, LocalDate birthDate,
                              String mobileNumber, LocalDate consentDate, String householdRoleCode, String receiptMethodCode,
                              String error) {}

    public static class InvalidFileException extends RuntimeException {
        public InvalidFileException(String message) {
            super(message);
        }
    }

    public static List<ResidentRow> read(InputStream in) {
        try (Workbook workbook = WorkbookFactory.create(in)) {
            Sheet sheet = workbook.getSheetAt(0);
            DataFormatter formatter = new DataFormatter();
            Map<String, Integer> columns = findColumns(sheet.getRow(sheet.getFirstRowNum()), formatter);

            List<ResidentRow> rows = new ArrayList<>();
            for (int r = sheet.getFirstRowNum() + 1; r <= sheet.getLastRowNum(); r++) {
                Row row = sheet.getRow(r);
                if (row == null) continue;
                String dong = strip(text(row, columns.get(DONG), formatter), DONG);
                String ho = strip(text(row, columns.get(HO), formatter), HO);
                String name = text(row, columns.get(NAME), formatter);
                Cell birthCell = row.getCell(columns.get(BIRTH));
                String birthText = text(row, columns.get(BIRTH), formatter);
                String mobile = mobile(text(row, columns.get(MOBILE), formatter));
                Cell consentCell = columns.containsKey(CONSENT) ? row.getCell(columns.get(CONSENT)) : null;
                String consentText = text(row, columns.get(CONSENT), formatter);
                String roleText = text(row, columns.get(ROLE), formatter).replaceAll("\\s+", "");
                String receiptText = text(row, columns.get(RECEIPT), formatter).replaceAll("\\s+", "");
                if (dong.isEmpty() && ho.isEmpty() && name.isEmpty() && birthText.isEmpty() && mobile.isEmpty() && consentText.isEmpty()
                        && roleText.isEmpty() && receiptText.isEmpty()) continue;
                if (rows.size() >= MAX_ROWS) {
                    throw new InvalidFileException("한 번에 " + MAX_ROWS + "줄까지 올릴 수 있습니다.");
                }

                LocalDate consentDate = null;
                String error = null;
                try {
                    consentDate = date(consentCell, consentText);
                } catch (DateTimeParseException e) {
                    error = "동의일을 날짜(예: 2026-12-05)로 적어 주세요.";
                }
                LocalDate birthDate = null;
                String birthError = null;
                try {
                    birthDate = date(birthCell, birthText);
                    if (birthDate == null) birthError = "생년월일을 적어 주세요.";
                    else if (!BirthDate.isValid(birthDate, LocalDate.now())) birthError = "생년월일을 확인해 주세요.";
                } catch (DateTimeParseException e) {
                    birthError = "생년월일을 날짜(예: 1985-03-15)로 적어 주세요.";
                }
                String role = householdRole(roleText);
                String receipt = receiptMethod(receiptText);
                if (dong.isEmpty() || ho.isEmpty()) error = "동·호를 적어 주세요.";
                else if (name.isEmpty()) error = "이름을 적어 주세요.";
                else if (name.length() > 20) error = "이름은 20자까지입니다.";
                else if (birthError != null) error = birthError;
                else if (!mobile.matches("01[016789]\\d{7,8}")) error = "휴대전화 번호를 확인해 주세요.";
                else if (!roleText.isEmpty() && role == null) error = "구분은 세대주 또는 세대원으로 적어 주세요.";
                else if (!receiptText.isEmpty() && receipt == null) error = "접수방법은 오프라인 또는 온라인으로 적어 주세요.";
                rows.add(new ResidentRow(r + 1, dong, ho, name, birthError == null ? birthDate : null, mobile, consentDate,
                        role, receipt, error));
            }
            return rows;
        } catch (IOException | RuntimeException e) {
            if (e instanceof InvalidFileException invalid) throw invalid;
            throw new InvalidFileException("엑셀 파일(xlsx, xls)을 읽지 못했습니다.");
        }
    }

    public static byte[] template() {
        try (XSSFWorkbook workbook = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Sheet sheet = workbook.createSheet("명단");
            Row header = sheet.createRow(0);
            for (int c = 0; c < TEMPLATE_HEADERS.size(); c++) {
                header.createCell(c).setCellValue(TEMPLATE_HEADERS.get(c));
                sheet.setColumnWidth(c, 16 * 256);
            }
            // 동의일 말고는 모두 글자로 둔다 (숫자로 바뀌면 전화번호 앞의 0 이 사라지고, 생년월일은 적은 그대로 남아야 한다)
            var textStyle = workbook.createCellStyle();
            textStyle.setDataFormat(workbook.createDataFormat().getFormat("@"));
            for (int c = 0; c < TEMPLATE_HEADERS.size(); c++) {
                if (c != TEMPLATE_HEADERS.indexOf(CONSENT)) sheet.setDefaultColumnStyle(c, textStyle);
            }

            Sheet guide = workbook.createSheet("적는 방법");
            String[] lines = {
                    "첫 시트(명단)의 둘째 줄부터 한 사람씩 적습니다. 제목 줄은 지우지 마세요.",
                    "동: 101 처럼 숫자만 (101동 도 됩니다)",
                    "호: 201 처럼 숫자만 (201호 도 됩니다)",
                    "이름: 가입할 때 입력할 이름과 같게 (20자까지)",
                    "생년월일: 1985-03-15 (19850315 도 됩니다)",
                    "전화번호: 010-1234-5678 (하이픈은 없어도 됩니다)",
                    "동의일: 정보제공 동의를 받은 날, 예: 2026-12-05 (비워도 됩니다)",
                    "구분: 세대주 또는 세대원 (세대주는 한 세대에 1명만, 비워도 됩니다)",
                    "접수방법: 오프라인(종이, 현장) 또는 온라인(구글 폼) (비워도 됩니다)",
                    "가입할 때 입력한 이름·생년월일·동·호수가 명단과 같으면 바로 승인됩니다.",
                    "이미 명단에 있는 사람이나 잘못 적은 줄이 하나라도 있으면 파일 전체가 올라가지 않습니다. 고친 뒤 다시 올려 주세요.",
            };
            for (int i = 0; i < lines.length; i++) guide.createRow(i).createCell(0).setCellValue(lines[i]);
            guide.setColumnWidth(0, 80 * 256);

            workbook.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new IllegalStateException("양식 파일을 만들지 못했습니다.", e);
        }
    }

    private static Map<String, Integer> findColumns(Row header, DataFormatter formatter) {
        Map<String, Integer> columns = new HashMap<>();
        if (header != null) {
            for (Cell cell : header) {
                String title = formatter.formatCellValue(cell).replaceAll("\\s+", "");
                // "호수", "휴대전화", "정보제공 동의일" 처럼 적어도 찾는다
                if (title.equals(DONG)) columns.putIfAbsent(DONG, cell.getColumnIndex());
                else if (title.startsWith(HO)) columns.putIfAbsent(HO, cell.getColumnIndex());
                else if (title.contains(NAME) || title.equals("성명")) columns.putIfAbsent(NAME, cell.getColumnIndex());
                else if (title.contains("생년")) columns.putIfAbsent(BIRTH, cell.getColumnIndex());
                else if (title.contains("전화") || title.contains("연락처") || title.contains("휴대")) columns.putIfAbsent(MOBILE, cell.getColumnIndex());
                else if (title.contains(CONSENT)) columns.putIfAbsent(CONSENT, cell.getColumnIndex());
                else if (title.contains(ROLE)) columns.putIfAbsent(ROLE, cell.getColumnIndex());
                else if (title.contains("접수")) columns.putIfAbsent(RECEIPT, cell.getColumnIndex());
            }
        }
        if (!columns.keySet().containsAll(List.of(DONG, HO, NAME, BIRTH, MOBILE))) {
            throw new InvalidFileException("첫 줄에 동, 호, 이름, 생년월일, 전화번호 제목이 있어야 합니다. 양식을 받아 적어 주세요.");
        }
        return columns;
    }

    private static String text(Row row, Integer column, DataFormatter formatter) {
        if (column == null) return "";
        Cell cell = row.getCell(column);
        if (cell == null) return "";
        // 숫자 칸은 소수점·천 단위 쉼표 없이 읽는다 (101 → "101")
        if (cell.getCellType() == CellType.NUMERIC && !DateUtil.isCellDateFormatted(cell)) {
            double value = cell.getNumericCellValue();
            if (value == Math.rint(value)) return String.valueOf((long) value);
        }
        return formatter.formatCellValue(cell).trim();
    }

    /** 세대주·세대원이 아니면 null */
    static String householdRole(String value) {
        if (value.equals("세대주")) return CommCd.HouseholdRole.HEAD;
        if (value.equals("세대원")) return CommCd.HouseholdRole.MEMBER;
        return null;
    }

    /** "오프라인(종이)", "현장", "구글 폼" 처럼 적어도 읽는다. 알 수 없으면 null */
    static String receiptMethod(String value) {
        String text = value.toLowerCase();
        if (text.contains("오프라인") || text.contains("종이") || text.contains("현장") || text.contains("offline")) return CommCd.ReceiptMethod.OFFLINE;
        if (text.contains("온라인") || text.contains("구글") || text.contains("online")) return CommCd.ReceiptMethod.ONLINE;
        return null;
    }

    static String strip(String value, String suffix) {
        String trimmed = value.trim();
        return trimmed.endsWith(suffix) ? trimmed.substring(0, trimmed.length() - suffix.length()).trim() : trimmed;
    }

    /** 엑셀이 앞의 0 을 지운 번호(1012345678)는 되살린다 */
    static String mobile(String value) {
        String digits = MobileNumberCipher.normalize(value);
        return digits.length() == 10 && digits.startsWith("1") ? "0" + digits : digits;
    }

    private static DateTimeFormatter dateFormat(String pattern) {
        return DateTimeFormatter.ofPattern(pattern).withResolverStyle(ResolverStyle.STRICT);
    }

    private static LocalDate date(Cell cell, String text) {
        if (cell != null && cell.getCellType() == CellType.NUMERIC && DateUtil.isCellDateFormatted(cell)) {
            return cell.getLocalDateTimeCellValue().toLocalDate();
        }
        if (text.isEmpty()) return null;
        String value = text.replaceAll("\\s+", "").replaceAll("\\.$", "");
        for (DateTimeFormatter format : DATE_FORMATS) {
            try {
                return LocalDate.parse(value, format);
            } catch (DateTimeParseException ignored) {
                // 다음 형식으로 읽어 본다
            }
        }
        throw new DateTimeParseException("날짜 형식이 아닙니다", value, 0);
    }
}
