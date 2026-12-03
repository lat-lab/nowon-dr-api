package com.companywe.communitydr.api.util;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;

class BirthDateTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 2);

    @Test
    void 연_월_일_모양의_실제_날짜만_읽는다() {
        assertEquals(Optional.of(LocalDate.of(1985, 3, 15)), BirthDate.parse("1985-03-15", TODAY));
        assertEquals(Optional.of(LocalDate.of(1985, 3, 15)), BirthDate.parse(" 1985-03-15 ", TODAY));
        assertTrue(BirthDate.parse(null, TODAY).isEmpty());
        assertTrue(BirthDate.parse("", TODAY).isEmpty());
        assertTrue(BirthDate.parse("19850315", TODAY).isEmpty());
        assertTrue(BirthDate.parse("1985-3-15", TODAY).isEmpty());
        assertTrue(BirthDate.parse("1985-02-30", TODAY).isEmpty());
        assertTrue(BirthDate.parse("1985-13-01", TODAY).isEmpty());
    }

    @Test
    void 오늘보다_뒤이거나_1900년보다_앞이면_읽지_않는다() {
        assertTrue(BirthDate.parse("2026-12-03", TODAY).isEmpty());
        assertTrue(BirthDate.parse("1899-12-31", TODAY).isEmpty());
        assertTrue(BirthDate.parse("2026-12-02", TODAY).isPresent());
        assertTrue(BirthDate.parse("1900-01-01", TODAY).isPresent());
    }

    @Test
    void 열네_번째_생일부터_만_14세_이상이다() {
        assertTrue(BirthDate.isOldEnough(LocalDate.of(2012, 12, 2), TODAY));
        assertTrue(BirthDate.isOldEnough(LocalDate.of(1950, 1, 1), TODAY));
        assertFalse(BirthDate.isOldEnough(LocalDate.of(2012, 12, 3), TODAY));
        assertFalse(BirthDate.isOldEnough(LocalDate.of(2020, 5, 5), TODAY));
    }
}
