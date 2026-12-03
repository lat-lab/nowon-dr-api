package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.meter.MeterDevice;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class MeterBackfillServiceTest {
    private static final MeterDevice METER = new MeterDevice(1L, "ND0000000000001");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 23, 3, 30, 0);

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final MeterCollectService meterCollectService = mock(MeterCollectService.class);
    private final PowerAggregateService powerAggregateService = mock(PowerAggregateService.class);
    private MeterBackfillService service;

    @BeforeEach
    void setUp() {
        service = new MeterBackfillService(jdbcTemplate, meterCollectService, powerAggregateService);
        ReflectionTestUtils.setField(service, "backfillDays", 7);
        when(meterCollectService.isEnabled()).thenReturn(true);
        when(meterCollectService.findDevices()).thenReturn(List.of(METER));
    }

    @SuppressWarnings("unchecked")
    private void missing(List<LocalDateTime> minutes) {
        when(jdbcTemplate.query(anyString(), any(RowMapper.class), any(), any(), any(), any())).thenReturn(new ArrayList<>(minutes));
    }

    private static List<LocalDateTime> minutes(LocalDateTime from, int count) {
        List<LocalDateTime> list = new ArrayList<>();
        for (int i = 0; i < count; i++) list.add(from.plusMinutes(i));
        return list;
    }

    @Test
    void 이어진_분끼리_묶어_구간으로_만든다() {
        List<LocalDateTime> missing = new ArrayList<>(minutes(LocalDateTime.of(2026, 11, 22, 13, 0), 3));
        missing.addAll(minutes(LocalDateTime.of(2026, 11, 22, 18, 30), 1));

        List<LocalDateTime[]> ranges = MeterBackfillService.toRanges(missing, 1440);

        assertEquals(2, ranges.size());
        assertArrayEquals(new LocalDateTime[]{LocalDateTime.of(2026, 11, 22, 13, 0), LocalDateTime.of(2026, 11, 22, 13, 2)}, ranges.get(0));
        assertArrayEquals(new LocalDateTime[]{LocalDateTime.of(2026, 11, 22, 18, 30), LocalDateTime.of(2026, 11, 22, 18, 30)}, ranges.get(1));
    }

    @Test
    void 한_구간은_하루를_넘지_않게_나눈다() {
        List<LocalDateTime[]> ranges = MeterBackfillService.toRanges(minutes(LocalDateTime.of(2026, 11, 20, 0, 0), 2000), 1440);

        assertEquals(2, ranges.size());
        assertArrayEquals(new LocalDateTime[]{LocalDateTime.of(2026, 11, 20, 0, 0), LocalDateTime.of(2026, 11, 20, 23, 59)}, ranges.get(0));
        assertArrayEquals(new LocalDateTime[]{LocalDateTime.of(2026, 11, 21, 0, 0), LocalDateTime.of(2026, 11, 21, 9, 19)}, ranges.get(1));
    }

    @Test
    void 접속_정보가_없으면_아무것도_하지_않는다() {
        when(meterCollectService.isEnabled()).thenReturn(false);

        assertEquals(0, service.backfill(NOW));
        verify(meterCollectService, never()).findDevices();
        verify(meterCollectService, never()).collectRange(any(), any(), any());
    }

    @Test
    void 빠진_분이_없으면_아무것도_요청하지_않는다() {
        missing(List.of());

        assertEquals(0, service.backfill(NOW));
        verify(meterCollectService, never()).collectRange(any(), any(), any());
    }

    @Test
    void 빠진_구간을_다시_받고_그_구간의_5분_15분_값과_그날의_피크를_다시_계산한다() {
        LocalDateTime from = LocalDateTime.of(2026, 11, 22, 13, 5);
        LocalDateTime to = LocalDateTime.of(2026, 11, 22, 13, 14);
        missing(minutes(from, 10));
        when(meterCollectService.collectRange(METER, from, to)).thenReturn(10);

        assertEquals(10, service.backfill(NOW));
        verify(powerAggregateService).reaggregate(1L, from, to, NOW);
        verify(powerAggregateService).aggregateDaily(1L, LocalDate.of(2026, 11, 22));
    }

    @Test
    void 다시_요청해도_값이_없으면_집계를_건드리지_않는다() {
        missing(minutes(LocalDateTime.of(2026, 11, 22, 13, 5), 1));
        when(meterCollectService.collectRange(any(), any(), any())).thenReturn(0);

        assertEquals(0, service.backfill(NOW));
        verify(powerAggregateService, never()).reaggregate(anyLong(), any(), any(), any());
        verify(powerAggregateService, never()).aggregateDaily(anyLong(), any());
    }

    @Test
    void 자정을_걸친_구간은_두_날의_피크를_다시_계산한다() {
        LocalDateTime from = LocalDateTime.of(2026, 11, 21, 23, 50);
        LocalDateTime to = LocalDateTime.of(2026, 11, 22, 0, 9);
        missing(minutes(from, 20));
        when(meterCollectService.collectRange(METER, from, to)).thenReturn(20);

        service.backfill(NOW);
        verify(powerAggregateService).aggregateDaily(1L, LocalDate.of(2026, 11, 21));
        verify(powerAggregateService).aggregateDaily(1L, LocalDate.of(2026, 11, 22));
    }

    @Test
    void 오늘_빠진_구간도_오늘의_피크까지_다시_계산한다() {
        // 피크의 오늘 줄은 값이 들어오는 대로 갱신하므로 같이 다시 계산한다
        LocalDateTime from = LocalDateTime.of(2026, 11, 23, 3, 10);
        LocalDateTime to = LocalDateTime.of(2026, 11, 23, 3, 20);
        missing(minutes(from, 11));
        when(meterCollectService.collectRange(METER, from, to)).thenReturn(11);

        service.backfill(NOW);
        verify(powerAggregateService).reaggregate(1L, from, to, NOW);
        verify(powerAggregateService).aggregateDaily(1L, LocalDate.of(2026, 11, 23));
    }
}
