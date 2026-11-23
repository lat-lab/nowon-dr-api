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
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 보충 수집: 최근 며칠의 1분값에서 빠진 분만 다시 받고, 채워진 구간의 집계를 다시 계산한다 */
class MeterBackfillServiceTest {
    private static final MeterDevice METER = new MeterDevice("METER-001", "METER", "site-1");
    private static final MeterDevice HEATPUMP = new MeterDevice("HP-001", "HEATPUMP", "site-1");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 23, 3, 30, 0);

    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private final MeterCollectService meterCollectService = mock(MeterCollectService.class);
    private final PowerAggregateService powerAggregateService = mock(PowerAggregateService.class);
    private MeterBackfillService service;

    @BeforeEach
    void setUp() {
        service = new MeterBackfillService(jdbcTemplate, meterCollectService, powerAggregateService);
        ReflectionTestUtils.setField(service, "backfillDays", 7);
        when(meterCollectService.findDevices()).thenReturn(List.of(HEATPUMP, METER));
    }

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
    void 빠진_분이_없으면_아무것도_요청하지_않는다() {
        missing(List.of());

        assertEquals(0, service.backfill(NOW));
        verify(meterCollectService, never()).collectRange(any(), any(), any());
    }

    @Test
    void 빠진_구간을_다시_받고_그_구간의_15분값과_그날의_일별_집계를_다시_계산한다() {
        // 어제 13:05~13:14 의 1분값이 빠져 있다
        LocalDateTime from = LocalDateTime.of(2026, 11, 22, 13, 5);
        LocalDateTime to = LocalDateTime.of(2026, 11, 22, 13, 14);
        missing(minutes(from, 10));
        when(meterCollectService.collectRange(METER, from, to)).thenReturn(10);

        assertEquals(10, service.backfill(NOW));
        // 유연자원(히트펌프)은 보충하지 않는다
        verify(meterCollectService, never()).collectRange(org.mockito.ArgumentMatchers.eq(HEATPUMP), any(), any());
        verify(powerAggregateService).reaggregate15min(LocalDateTime.of(2026, 11, 22, 13, 0), LocalDateTime.of(2026, 11, 22, 13, 15));
        verify(powerAggregateService).aggregateDaily(LocalDate.of(2026, 11, 22));
    }

    @Test
    void 다시_요청해도_값이_없으면_집계를_건드리지_않는다() {
        missing(minutes(LocalDateTime.of(2026, 11, 22, 13, 5), 10));
        when(meterCollectService.collectRange(any(), any(), any())).thenReturn(0);

        assertEquals(0, service.backfill(NOW));
        verify(powerAggregateService, never()).reaggregate15min(any(), any());
        verify(powerAggregateService, never()).aggregateDaily(any());
    }

    @Test
    void 오늘_빠진_구간은_15분값만_다시_계산하고_일별_집계는_내일로_둔다() {
        // 오늘 03:10~03:20 이 빠졌다 (03:15~03:30 구간은 03:30 에 막 끝났다)
        LocalDateTime from = LocalDateTime.of(2026, 11, 23, 3, 10);
        LocalDateTime to = LocalDateTime.of(2026, 11, 23, 3, 20);
        missing(minutes(from, 11));
        when(meterCollectService.collectRange(METER, from, to)).thenReturn(11);

        service.backfill(NOW);
        verify(powerAggregateService).reaggregate15min(LocalDateTime.of(2026, 11, 23, 3, 0), LocalDateTime.of(2026, 11, 23, 3, 30));
        verify(powerAggregateService, never()).aggregateDaily(any());
    }
}
