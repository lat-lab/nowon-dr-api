package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Holiday;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.error.exception.EventException;
import com.companywe.communitydr.api.repository.HolidayRepository;
import com.companywe.communitydr.api.service.ExpectedBaselineService.ExpectedBaselineDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ExpectedBaselineServiceTest {
    private static final UUID SITE = UUID.fromString("0cbb8022-1790-4e7f-922c-fa19129d625f");
    /** 2026-12-04 는 금요일 */
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 4);
    private static final LocalTime START = LocalTime.of(13, 0);

    private final OperatorSiteService operatorSiteService = mock(OperatorSiteService.class);
    private final DemandService demandService = mock(DemandService.class);
    private final HolidayRepository holidayRepository = mock(HolidayRepository.class);
    private final Site site = mock(Site.class);
    private ExpectedBaselineService service;

    @BeforeEach
    void setUp() {
        service = new ExpectedBaselineService(operatorSiteService, demandService, holidayRepository);
        when(site.getSiteUuid()).thenReturn(SITE);
        when(holidayRepository.findAllByDateBetween(any(), any())).thenReturn(List.of());
    }

    private void day(LocalDate day, int samples, Double averageKw) {
        LocalDateTime to = day.atTime(START);
        when(demandService.count1minSamples(SITE, to.minusHours(1), to)).thenReturn(samples);
        when(demandService.average5minKw(SITE, to.minusHours(1), to)).thenReturn(averageKw);
    }

    @Test
    void 최근_평일_다섯_날의_같은_시간대를_평균한다() {
        // 목(12/3) 수 화 월(11/30) 금(11/27) 다섯 날. 그 앞의 목(11/26)은 들어가지 않는다
        day(LocalDate.of(2026, 12, 3), 60, 1.0);
        day(LocalDate.of(2026, 12, 2), 60, 2.0);
        day(LocalDate.of(2026, 12, 1), 60, 3.0);
        day(LocalDate.of(2026, 11, 30), 60, 4.0);
        day(LocalDate.of(2026, 11, 27), 60, 5.0);
        day(LocalDate.of(2026, 11, 26), 60, 100.0);

        ExpectedBaselineDto result = service.get(site, START, TODAY);

        assertEquals(3.0, result.expectedBaselineKw());
        assertEquals(5, result.dayCount());
        assertEquals("12:00", result.fromTime());
        assertEquals("13:00", result.toTime());
    }

    @Test
    void 주말과_공휴일은_건너뛴다() {
        Holiday holiday = mock(Holiday.class);
        when(holiday.getDate()).thenReturn(LocalDate.of(2026, 12, 3));
        when(holidayRepository.findAllByDateBetween(any(), any())).thenReturn(List.of(holiday));
        day(LocalDate.of(2026, 12, 3), 60, 100.0);
        day(LocalDate.of(2026, 11, 29), 60, 100.0);  // 일요일
        day(LocalDate.of(2026, 11, 28), 60, 100.0);  // 토요일
        day(LocalDate.of(2026, 12, 2), 60, 1.0);
        day(LocalDate.of(2026, 12, 1), 60, 2.0);

        ExpectedBaselineDto result = service.get(site, START, TODAY);

        assertEquals(1.5, result.expectedBaselineKw());
        assertEquals(2, result.dayCount());
        LocalDateTime sunday = LocalDate.of(2026, 11, 29).atTime(START);
        verify(demandService, never()).count1minSamples(eq(SITE), eq(sunday.minusHours(1)), eq(sunday));
    }

    @Test
    void 값이_모자란_날은_빼고_있는_날만으로_평균한다() {
        day(LocalDate.of(2026, 12, 3), 47, 100.0);  // 60분 중 47개 (80% 미만)
        day(LocalDate.of(2026, 12, 2), 48, 1.2);
        day(LocalDate.of(2026, 12, 1), 60, 1.366);

        ExpectedBaselineDto result = service.get(site, START, TODAY);

        assertEquals(1.28, result.expectedBaselineKw()); // (1.2 + 1.366) ÷ 2 = 1.283 → 소수 둘째 자리
        assertEquals(2, result.dayCount());
    }

    @Test
    void 쓸_수_있는_날이_없으면_값이_비어_있다() {
        ExpectedBaselineDto result = service.get(site, START, TODAY);

        assertNull(result.expectedBaselineKw());
        assertEquals(0, result.dayCount());
    }

    @Test
    void 오늘의_값은_쓰지_않는다() {
        day(TODAY, 60, 100.0);
        day(LocalDate.of(2026, 12, 3), 60, 1.0);

        assertEquals(1.0, service.get(site, START, TODAY).expectedBaselineKw());
    }

    @Test
    void 자정_직후에_시작하면_시간대가_전날로_넘어간다() {
        LocalTime start = LocalTime.of(0, 30);
        LocalDateTime to = LocalDate.of(2026, 12, 3).atTime(start);
        when(demandService.count1minSamples(SITE, to.minusHours(1), to)).thenReturn(60);
        when(demandService.average5minKw(SITE, to.minusHours(1), to)).thenReturn(0.5);

        ExpectedBaselineDto result = service.get(site, start, TODAY);

        assertEquals(0.5, result.expectedBaselineKw());
        assertEquals("23:30", result.fromTime());
        assertEquals("00:30", result.toTime());
    }

    @Test
    void 시각_형식이_틀리면_거절한다() {
        assertThrows(EventException.class, () -> service.get(null, "25:00"));
        assertThrows(EventException.class, () -> service.get(null, null));
    }

    @Test
    void 맡지_않은_건물은_조회할_수_없다() {
        when(operatorSiteService.getSites()).thenReturn(List.of(site));

        assertThrows(EventException.class, () -> service.get(UUID.randomUUID().toString(), "13:00"));
    }
}
