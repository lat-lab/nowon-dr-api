package com.companywe.communitydr.api.service;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PowerAggregateServiceTest {

    @Test
    void 시각을_15분_단위로_내린다() {
        assertEquals(LocalDateTime.of(2026, 11, 18, 13, 0), PowerAggregateService.floor15(LocalDateTime.of(2026, 11, 18, 13, 0, 0)));
        assertEquals(LocalDateTime.of(2026, 11, 18, 13, 0), PowerAggregateService.floor15(LocalDateTime.of(2026, 11, 18, 13, 14, 59)));
        assertEquals(LocalDateTime.of(2026, 11, 18, 13, 15), PowerAggregateService.floor15(LocalDateTime.of(2026, 11, 18, 13, 15, 10)));
        assertEquals(LocalDateTime.of(2026, 11, 18, 23, 45), PowerAggregateService.floor15(LocalDateTime.of(2026, 11, 18, 23, 59, 59)));
    }
}
