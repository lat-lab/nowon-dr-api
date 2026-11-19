package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.EventException;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

/** 수동 발령의 시각 규칙: 15분 단위, 같은 날, 최소 15분, 지금 이후 */
class EventServiceTest {
    private final LocalDateTime now = LocalDateTime.of(2026, 11, 19, 10, 0);

    private static LocalDateTime t(int hour, int minute) {
        return LocalDateTime.of(2026, 11, 19, hour, minute);
    }

    private void assertInvalid(LocalDateTime start, LocalDateTime end) {
        EventException e = assertThrows(EventException.class, () -> EventService.validateTime(start, end, now));
        assertEquals(ErrorCode.INVALID_EVENT_TIME, e.getErrorCode());
    }

    @Test
    void 십오분_단위의_지금_이후_시각이면_통과한다() {
        assertDoesNotThrow(() -> EventService.validateTime(t(13, 0), t(13, 30), now));
        assertDoesNotThrow(() -> EventService.validateTime(t(13, 15), t(13, 30), now)); // 최소 15분
        assertDoesNotThrow(() -> EventService.validateTime(t(13, 0), t(13, 45), now));
    }

    @Test
    void 십오분_단위가_아니면_발령할_수_없다() {
        assertInvalid(t(13, 10), t(13, 30));
        assertInvalid(t(13, 0), t(13, 20));
        assertInvalid(t(13, 0).withSecond(30), t(13, 30));
    }

    @Test
    void 종료가_시작보다_늦어야_하고_최소_15분이다() {
        assertInvalid(t(13, 30), t(13, 30));
        assertInvalid(t(13, 30), t(13, 0));
    }

    @Test
    void 지난_시각이나_지금_시각으로는_발령할_수_없다() {
        assertInvalid(t(9, 0), t(9, 30));
        assertInvalid(t(10, 0), t(10, 30));
    }

    @Test
    void 날을_넘기는_캠페인은_발령할_수_없다() {
        assertInvalid(t(23, 30), LocalDateTime.of(2026, 11, 20, 0, 0));
    }
}
