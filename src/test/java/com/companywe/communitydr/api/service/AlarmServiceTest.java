package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.alarm.AlarmSendResult;
import com.companywe.communitydr.api.alarm.AlarmSender;
import com.companywe.communitydr.api.domain.AlarmHistory;
import com.companywe.communitydr.api.domain.AlarmHistoryDetail;
import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.repository.AlarmHistoryDetailRepository;
import com.companywe.communitydr.api.repository.AlarmHistoryRepository;
import com.companywe.communitydr.api.repository.UsersRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AlarmServiceTest {
    private static final UUID SITE = UUID.randomUUID();

    private final AlarmSender alarmSender = mock(AlarmSender.class);
    private final UsersRepository usersRepository = mock(UsersRepository.class);
    private final AlarmHistoryRepository alarmHistoryRepository = mock(AlarmHistoryRepository.class);
    private final AlarmHistoryDetailRepository alarmHistoryDetailRepository = mock(AlarmHistoryDetailRepository.class);
    private final AlarmService service = new AlarmService(alarmSender, usersRepository, alarmHistoryRepository, alarmHistoryDetailRepository);
    private final DrEvent event = mock(DrEvent.class);

    @BeforeEach
    void setUp() {
        Site site = mock(Site.class);
        when(site.getSiteUuid()).thenReturn(SITE);
        when(site.getSiteName()).thenReturn("노원 에너지제로주택");
        when(event.getSite()).thenReturn(site);
        // 2026-12-04 는 금요일
        when(event.getEventStartDateTime()).thenReturn(LocalDateTime.of(2026, 12, 4, 13, 0));
        when(event.getEventEndDateTime()).thenReturn(LocalDateTime.of(2026, 12, 4, 14, 0));
        when(event.getJoinCloseDateTime()).thenReturn(LocalDateTime.of(2026, 12, 4, 13, 30));
        when(event.getTargetReductionKw()).thenReturn(0.3);
        when(alarmSender.channel()).thenReturn("KAKAO");
        when(alarmHistoryRepository.save(any())).thenAnswer(call -> call.getArgument(0));
    }

    private static Users user(boolean notiUse) {
        Users user = mock(Users.class);
        when(user.getNotiUseFlag()).thenReturn(notiUse);
        when(user.getUserUuid()).thenReturn(UUID.randomUUID());
        return user;
    }

    @Test
    void 예정과_시작_알림은_일시와_참여_마감_시각을_넣는다() {
        Map<String, String> expected = Map.of("건물명", "노원 에너지제로주택", "캠페인일자", "12월 4일(금)",
                "시작시각", "13:00", "종료시각", "14:00", "목표감축량", "0.3", "참여마감시각", "13:30");

        assertEquals(expected, AlarmService.parameters(event, "PLANNED", null));
        assertEquals(expected, AlarmService.parameters(event, "START", null));
    }

    @Test
    void 참여_완료는_목표_감축량을_감축_독려는_지금까지의_감축량도_넣는다() {
        when(event.getTargetReductionKw()).thenReturn(40.0);
        assertEquals(Map.of("건물명", "노원 에너지제로주택", "캠페인일자", "12월 4일(금)", "시작시각", "13:00", "종료시각", "14:00",
                "목표감축량", "40"), AlarmService.parameters(event, "JOIN", null));
        assertEquals(Map.of("건물명", "노원 에너지제로주택", "캠페인일자", "12월 4일(금)", "시작시각", "13:00", "종료시각", "14:00",
                "목표감축량", "40", "감축량", "12.35"), AlarmService.parameters(event, "URGE", SettlementCalculator.calculate(100.0, 87.65, 40.0)));
    }

    @Test
    void 종료_알림은_감축_결과와_감축률을_넣는다() {
        Map<String, String> achieved = AlarmService.parameters(event, "END", SettlementCalculator.calculate(3.0, 2.8, 0.2));
        assertEquals(Map.of("건물명", "노원 에너지제로주택", "캠페인일자", "12월 4일(금)", "시작시각", "13:00", "종료시각", "14:00",
                "감축결과", "0.2 kW", "감축률", "6.7"), achieved);

        Map<String, String> missed = AlarmService.parameters(event, "END", SettlementCalculator.calculate(3.0, 3.2, 0.2));
        assertEquals("0 kW", missed.get("감축결과"));
        assertEquals("0", missed.get("감축률"));

        Map<String, String> unknown = AlarmService.parameters(event, "END", SettlementCalculator.calculate(3.0, null, 0.2));
        assertEquals("집계 중", unknown.get("감축결과"));
        assertEquals("-", unknown.get("감축률"));
    }

    @Test
    void 취소_알림은_취소_사유를_넣고_비어_있으면_기본_문구를_넣는다() {
        when(event.getCancelReason()).thenReturn(" 설비 점검 ");
        assertEquals("설비 점검", AlarmService.parameters(event, "CANCEL", null).get("취소사유"));
        assertFalse(AlarmService.parameters(event, "CANCEL", null).containsKey("참여마감시각"));

        when(event.getCancelReason()).thenReturn(null);
        assertEquals("운영 사정", AlarmService.parameters(event, "CANCEL", null).get("취소사유"));
        when(event.getCancelReason()).thenReturn("  ");
        assertEquals("운영 사정", AlarmService.parameters(event, "CANCEL", null).get("취소사유"));
    }

    @Test
    void 알림을_켠_주민에게만_보내고_결과를_이력에_남긴다() {
        Users on1 = user(true), off = user(false), on2 = user(true), on3 = user(true);
        when(usersRepository.findMembersBySite(SITE)).thenReturn(List.of(on1, off, on2, on3));
        when(alarmSender.send(eq("PLANNED"), any(), eq(List.of(on1, on2, on3))))
                .thenReturn(new AlarmSendResult(List.of("SUCCESS", "FAIL", "SUCCESS"), "실패 1건: [-1012] Invalid recipient number 1건"));

        AlarmHistory history = service.send(event, "PLANNED");

        assertEquals("PLANNED", history.getAlarmTypeCode());
        assertEquals("KAKAO", history.getChannelCode());
        assertEquals(3, history.getTargetCount());
        assertEquals(2, history.getSuccessCount());
        assertEquals(1, history.getFailCount());
        assertEquals("실패 1건: [-1012] Invalid recipient number 1건", history.getRemark());

        ArgumentCaptor<AlarmHistoryDetail> details = ArgumentCaptor.forClass(AlarmHistoryDetail.class);
        verify(alarmHistoryDetailRepository, times(3)).save(details.capture());
        assertEquals(List.of("SUCCESS", "FAIL", "SUCCESS"),
                details.getAllValues().stream().map(AlarmHistoryDetail::getSendResultCode).toList());
        assertEquals(on2.getUserUuid(), details.getAllValues().get(1).getUserUuid());
    }

    @Test
    void 받는_사람을_정하면_그중_알림을_켠_사람에게만_보낸다() {
        Users joined = user(true), other = user(true), off = user(false);
        List<UUID> onlyUsers = List.of(joined.getUserUuid(), off.getUserUuid());
        when(usersRepository.findMembersBySite(SITE)).thenReturn(List.of(joined, other, off));
        when(alarmSender.send(eq("JOIN"), any(), eq(List.of(joined)))).thenReturn(new AlarmSendResult(List.of("SUCCESS"), null));

        assertEquals(1, service.send(event, "JOIN", onlyUsers, null).getTargetCount());
    }

    @Test
    void 키가_없어_미발송이면_성공과_실패는_0건이다() {
        Users on1 = user(true), on2 = user(true);
        when(usersRepository.findMembersBySite(SITE)).thenReturn(List.of(on1, on2));
        when(alarmSender.send(any(), any(), any()))
                .thenReturn(new AlarmSendResult(List.of("NOT_SENT", "NOT_SENT"), "알림톡 키 설정 전 (미발송 2건)"));

        AlarmHistory history = service.send(event, "END");

        assertEquals(2, history.getTargetCount());
        assertEquals(0, history.getSuccessCount());
        assertEquals(0, history.getFailCount());
        assertEquals("알림톡 키 설정 전 (미발송 2건)", history.getRemark());
    }
}
