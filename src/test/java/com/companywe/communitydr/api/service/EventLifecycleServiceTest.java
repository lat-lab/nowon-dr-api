package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.repository.CreditHistoryRepository;
import com.companywe.communitydr.api.repository.DrEventParticipationRepository;
import com.companywe.communitydr.api.repository.DrEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 정산은 캠페인 구간의 계측값이 다 들어온 뒤에 한다 (정산은 한 번뿐이라 값이 빠지면 적게 확정된다) */
class EventLifecycleServiceTest {
    private static final long EVENT_ID = 6L;

    private final DrEventRepository drEventRepository = mock(DrEventRepository.class);
    private final DrEventParticipationRepository drEventParticipationRepository = mock(DrEventParticipationRepository.class);
    private final CreditHistoryRepository creditHistoryRepository = mock(CreditHistoryRepository.class);
    private final AlarmService alarmService = mock(AlarmService.class);
    private final JdbcTemplate jdbcTemplate = mock(JdbcTemplate.class);
    private EventLifecycleService service;

    @BeforeEach
    void setUp() {
        service = new EventLifecycleService(drEventRepository, drEventParticipationRepository, creditHistoryRepository,
                alarmService, jdbcTemplate);
        ReflectionTestUtils.setField(service, "settleDelaySeconds", 90);
        ReflectionTestUtils.setField(service, "settleMaxWaitMinutes", 1440);
        ReflectionTestUtils.setField(service, "firstCredit", 1000);
        ReflectionTestUtils.setField(service, "streakCredit", 1000);
        when(drEventParticipationRepository.findAllWithUserByEventId(EVENT_ID)).thenReturn(List.of());
    }

    /** 30분짜리 캠페인이 endedMinutesAgo 분 전에 끝났고, 계측값은 measuredMinutes 분만 들어와 있다 */
    private void given(long endedMinutesAgo, long measuredMinutes) {
        LocalDateTime end = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES).minusMinutes(endedMinutesAgo);
        Site site = mock(Site.class);
        when(site.getSiteUuid()).thenReturn(UUID.fromString("0c2a6b1e-5d47-4f3a-9b1c-6e8d2f4a7c10"));
        DrEvent event = mock(DrEvent.class);
        when(event.getEventId()).thenReturn(EVENT_ID);
        when(event.getSite()).thenReturn(site);
        when(event.getEventStartDateTime()).thenReturn(end.minusMinutes(30));
        when(event.getEventEndDateTime()).thenReturn(end);
        when(event.getUnitPrice()).thenReturn(500);
        when(event.durationHours()).thenReturn(0.5);
        when(drEventRepository.findById(EVENT_ID)).thenReturn(Optional.of(event));
        // 감축량 조회: 들어온 분 수만큼만 더해진다
        when(jdbcTemplate.queryForMap(anyString(), any(), any(), any(), any(), any(), any()))
                .thenReturn(Map.of("kwh", measuredMinutes * 10 / 60.0, "cbl", 70.0, "minutes", measuredMinutes));
        // 기준부하가 있는 분 수 = 30
        when(jdbcTemplate.queryForObject(anyString(), eq(Long.class), eq(EVENT_ID))).thenReturn(30L);
        when(drEventRepository.recordSettlement(eq(EVENT_ID), any(), any(), any(), any(), anyInt(), any())).thenReturn(1);
    }

    @Test
    void 계측값이_다_들어왔으면_정산한다() {
        given(2, 30);

        assertTrue(service.settle(EVENT_ID));
        verify(drEventRepository).recordSettlement(eq(EVENT_ID), any(), any(), eq(5.0), eq(2500), eq(0), any());
    }

    @Test
    void 계측값이_덜_들어왔으면_정산하지_않고_다음_실행으로_미룬다() {
        // 서버가 캠페인 도중 꺼졌다 켜진 직후: 30분 중 20분만 들어와 있다
        given(10, 20);

        assertFalse(service.settle(EVENT_ID));
        verify(drEventRepository, never()).recordSettlement(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void 기다릴_만큼_기다려도_들어오지_않으면_있는_값으로_정산한다() {
        given(1441, 20);

        assertTrue(service.settle(EVENT_ID));
        verify(drEventRepository).recordSettlement(eq(EVENT_ID), any(), any(), eq(3.3), eq(1650), eq(0), any());
    }
}
