package com.companywe.communitydr.api.domain;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 참여 가능 시간 = 예정 알림(시작 1시간 전)부터 종료 − 캠페인 시간의 절반 전까지 */
class DrEventTest {

    private static LocalDateTime t(int hour, int minute) {
        return LocalDateTime.of(2026, 12, 2, hour, minute);
    }

    private static DrEvent event(LocalDateTime start, LocalDateTime end) {
        return DrEvent.builder().eventStartDateTime(start).eventEndDateTime(end).targetReductionKw(0.5).eventStatusCode("PLANNED").build();
    }

    @Test
    void 한_시간_캠페인_13시_14시면_12시부터_13시30분까지() {
        DrEvent event = event(t(13, 0), t(14, 0));

        assertEquals(t(12, 0), event.getNotifyDateTime());
        assertEquals(t(13, 30), event.getJoinCloseDateTime());
    }

    @Test
    void 삼십분_캠페인_13시_13시30분이면_12시부터_13시15분까지() {
        DrEvent event = event(t(13, 0), t(13, 30));

        assertEquals(t(12, 0), event.getNotifyDateTime());
        assertEquals(t(13, 15), event.getJoinCloseDateTime());
    }

    @Test
    void 시작은_포함하고_마감_시각부터는_참여할_수_없다() {
        DrEvent event = event(t(13, 0), t(14, 0));

        assertFalse(event.isJoinableAt(t(11, 59)));
        assertTrue(event.isJoinableAt(t(12, 0)));
        assertTrue(event.isJoinableAt(t(13, 29)));
        assertFalse(event.isJoinableAt(t(13, 30)));
    }
}
