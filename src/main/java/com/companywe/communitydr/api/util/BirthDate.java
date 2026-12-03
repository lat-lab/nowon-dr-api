package com.companywe.communitydr.api.util;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Optional;
import java.util.regex.Pattern;

public final class BirthDate {
    private BirthDate() {}

    /** 가입할 수 있는 나이 (만) */
    public static final int MIN_AGE = 14;

    private static final Pattern FORMAT = Pattern.compile("^\\d{4}-\\d{2}-\\d{2}$");
    private static final LocalDate EARLIEST = LocalDate.of(1900, 1, 1);

    /** "2001-03-15" 모양만 읽는다. 없는 날짜, 오늘보다 뒤, 1900년보다 앞이면 비어 있다 */
    public static Optional<LocalDate> parse(String value, LocalDate today) {
        if (value == null || !FORMAT.matcher(value.trim()).matches()) return Optional.empty();
        try {
            LocalDate date = LocalDate.parse(value.trim(), DateTimeFormatter.ISO_LOCAL_DATE);
            return isValid(date, today) ? Optional.of(date) : Optional.empty();
        } catch (DateTimeParseException e) {
            return Optional.empty();
        }
    }

    public static boolean isValid(LocalDate birthDate, LocalDate today) {
        return birthDate != null && !birthDate.isAfter(today) && !birthDate.isBefore(EARLIEST);
    }

    /** 열네 번째 생일 당일부터 맞다 */
    public static boolean isOldEnough(LocalDate birthDate, LocalDate today) {
        return !birthDate.plusYears(MIN_AGE).isAfter(today);
    }
}
