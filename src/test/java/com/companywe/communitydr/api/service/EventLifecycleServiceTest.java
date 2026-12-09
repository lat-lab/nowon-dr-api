package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.domain.DrEventParticipation;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.EventException;
import com.companywe.communitydr.api.repository.AlarmHistoryRepository;
import com.companywe.communitydr.api.repository.DrEventParticipationRepository;
import com.companywe.communitydr.api.repository.DrEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class EventLifecycleServiceTest {
    private static final long EVENT_ID = 7L;
    private static final UUID SITE = UUID.randomUUID();
    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 2, 13, 0);
    private static final LocalDateTime END = START.plusHours(1);

    private final DrEventRepository drEventRepository = mock(DrEventRepository.class);
    private final AlarmService alarmService = mock(AlarmService.class);
    private final AlarmHistoryRepository alarmHistoryRepository = mock(AlarmHistoryRepository.class);
    private final DrEventParticipationRepository participationRepository = mock(DrEventParticipationRepository.class);
    private final DemandService demandService = mock(DemandService.class);
    private final EventLifecycleService service = new EventLifecycleService(
            drEventRepository, participationRepository, alarmHistoryRepository, alarmService, demandService);
    private final DrEvent event = mock(DrEvent.class);

    @BeforeEach
    void setUp() {
        when(event.getEventStartDateTime()).thenReturn(START);
        when(event.getEventEndDateTime()).thenReturn(END);
        when(event.getTargetReductionKw()).thenReturn(0.3);
        when(event.durationMinutes()).thenReturn(60L);
        Site site = mock(Site.class);
        when(site.getSiteUuid()).thenReturn(SITE);
        when(event.getSite()).thenReturn(site);
        when(drEventRepository.findById(EVENT_ID)).thenReturn(Optional.of(event));
        when(drEventRepository.findByIdForUpdate(EVENT_ID)).thenReturn(Optional.of(event));
        when(drEventRepository.changeStatus(EVENT_ID, "PLANNED", "RUNNING")).thenReturn(1);
        when(drEventRepository.changeStatus(EVENT_ID, "RUNNING", "ENDED")).thenReturn(1);
    }

    @Test
    void 시작_시각이_되면_진행으로_바꾸고_시작_알림을_보낸다() {
        assertTrue(service.start(EVENT_ID, START.plusSeconds(2)));
        verify(alarmService).send(event, "START");
    }

    @Test
    void 늦게_시작해도_아직_진행_중이면_시작_알림을_보낸다() {
        assertTrue(service.start(EVENT_ID, END.minusMinutes(1)));
        verify(alarmService).send(event, "START");
    }

    @Test
    void 종료_시각까지_지난_캠페인은_시작_알림_없이_상태만_넘기고_종료_알림만_보낸다() {
        // 서버가 캠페인 시간 내내 멈춰 있다가 켜졌다. 같은 실행에서 시작과 종료가 차례로 처리된다
        LocalDateTime now = END.plusMinutes(30);

        assertTrue(service.start(EVENT_ID, now));
        verify(alarmService, never()).send(any(), any());

        assertTrue(service.end(EVENT_ID));
        when(event.getEventStatusCode()).thenReturn("ENDED");
        assertTrue(service.notifyEnded(EVENT_ID, now));
        verify(alarmService).send(eq(event), eq("END"), isNull(), any());
        verify(alarmService, never()).send(event, "START");
    }

    @Test
    void 다른_실행이_이미_시작시킨_캠페인은_다시_알리지_않는다() {
        when(drEventRepository.changeStatus(EVENT_ID, "PLANNED", "RUNNING")).thenReturn(0);

        assertFalse(service.start(EVENT_ID, START.plusSeconds(2)));
        verifyNoInteractions(alarmService);
    }

    private SettlementCalculator.Result sentResult(String type) {
        ArgumentCaptor<SettlementCalculator.Result> result = ArgumentCaptor.forClass(SettlementCalculator.Result.class);
        verify(alarmService).send(eq(event), eq(type), any(), result.capture());
        return result.getValue();
    }

    @Test
    void 종료_알림은_마지막_계측값까지_들어온_뒤_감축_결과를_넣어_보낸다() {
        when(event.getEventStatusCode()).thenReturn("ENDED");
        when(demandService.count1minSamples(SITE, START.minusHours(1), START)).thenReturn(60);
        when(demandService.count1minSamples(SITE, START, END)).thenReturn(55);
        when(demandService.average5minKw(SITE, START.minusHours(1), START)).thenReturn(3.0);
        when(demandService.average5minKw(SITE, START, END)).thenReturn(2.6);

        assertFalse(service.notifyEnded(EVENT_ID, END.plusSeconds(2)));
        verifyNoInteractions(alarmService);

        when(demandService.count1minSamples(SITE, START, END)).thenReturn(60);
        assertTrue(service.notifyEnded(EVENT_ID, END.plusMinutes(5)));
        assertEquals(Boolean.TRUE, sentResult("END").goalAchieved());
    }

    @Test
    void 십분이_지나도_계측값이_모자라면_결과_없이_종료_알림을_보낸다() {
        when(event.getEventStatusCode()).thenReturn("ENDED");
        when(demandService.count1minSamples(SITE, START.minusHours(1), START)).thenReturn(60);
        when(demandService.count1minSamples(SITE, START, END)).thenReturn(30);
        when(demandService.average5minKw(any(), any(), any())).thenReturn(3.0);

        assertTrue(service.notifyEnded(EVENT_ID, END.plusMinutes(10)));
        assertFalse(sentResult("END").measured());
    }

    @Test
    void 종료_알림은_한_번만_보낸다() {
        when(event.getEventStatusCode()).thenReturn("ENDED");
        when(alarmHistoryRepository.existsByEvent_EventIdAndAlarmTypeCode(EVENT_ID, "END")).thenReturn(true);

        assertFalse(service.notifyEnded(EVENT_ID, END.plusMinutes(30)));
        verifyNoInteractions(alarmService);
    }

    private UUID participant() {
        UUID userUuid = UUID.randomUUID();
        Users user = mock(Users.class);
        when(user.getUserUuid()).thenReturn(userUuid);
        DrEventParticipation participation = mock(DrEventParticipation.class);
        when(participation.getUser()).thenReturn(user);
        when(participationRepository.findAllWithUserByEventId(EVENT_ID)).thenReturn(List.of(participation));
        return userUuid;
    }

    @Test
    void 감축량이_목표에_못_미치면_참여한_사람에게_독려_알림을_보낸다() {
        UUID userUuid = participant();
        when(event.getEventStatusCode()).thenReturn("RUNNING");
        when(event.getBaselineKw()).thenReturn(3.0);
        when(demandService.average5minKw(any(), any(), any())).thenReturn(2.9);

        service.urge(EVENT_ID, START.plusMinutes(30));
        verify(alarmService).send(eq(event), eq("URGE"), eq(List.of(userUuid)), any());
    }

    @Test
    void 목표를_채웠거나_감축량을_모르거나_이미_보냈으면_독려하지_않고_이유를_알린다() {
        participant();
        when(event.getEventStatusCode()).thenReturn("RUNNING");
        when(event.getBaselineKw()).thenReturn(3.0);
        when(demandService.average5minKw(any(), any(), any())).thenReturn(2.7);
        assertEquals(ErrorCode.EVENT_GOAL_REACHED, urgeError());

        when(demandService.average5minKw(any(), any(), any())).thenReturn(null);
        assertEquals(ErrorCode.EVENT_NOT_MEASURED, urgeError());

        when(demandService.average5minKw(any(), any(), any())).thenReturn(2.9);
        when(alarmHistoryRepository.existsByEvent_EventIdAndAlarmTypeCode(EVENT_ID, "URGE")).thenReturn(true);
        assertEquals(ErrorCode.EVENT_URGE_ALREADY_SENT, urgeError());
        verifyNoInteractions(alarmService);
    }

    @Test
    void 진행_중이_아니거나_참여한_세대가_없으면_독려하지_않는다() {
        when(event.getEventStatusCode()).thenReturn("PLANNED");
        assertEquals(ErrorCode.EVENT_NOT_RUNNING, urgeError());

        when(event.getEventStatusCode()).thenReturn("RUNNING");
        assertEquals(ErrorCode.EVENT_NO_PARTICIPANT, urgeError());
        verifyNoInteractions(alarmService);
    }

    private ErrorCode urgeError() {
        return assertThrows(EventException.class, () -> service.urge(EVENT_ID, START.plusMinutes(30))).getErrorCode();
    }
}
