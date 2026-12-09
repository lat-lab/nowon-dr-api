package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.CreditHistory;
import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.domain.DrEventParticipation;
import com.companywe.communitydr.api.domain.Section;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.domain.SiteDrConfig;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.repository.CreditHistoryRepository;
import com.companywe.communitydr.api.repository.DrEventParticipationRepository;
import com.companywe.communitydr.api.repository.DrEventRepository;
import com.companywe.communitydr.api.repository.SiteDrConfigRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class SettlementServiceTest {
    private static final long EVENT_ID = 7L;
    private static final UUID SITE = UUID.fromString("0cbb8022-1790-4e7f-922c-fa19129d625f");
    private static final UUID SECTION_A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID SECTION_B = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 2, 13, 0);
    private static final LocalDate NEXT_DAY = START.toLocalDate().plusDays(1);

    private final DrEventRepository drEventRepository = mock(DrEventRepository.class);
    private final DrEventParticipationRepository participationRepository = mock(DrEventParticipationRepository.class);
    private final CreditHistoryRepository creditHistoryRepository = mock(CreditHistoryRepository.class);
    private final SiteDrConfigRepository siteDrConfigRepository = mock(SiteDrConfigRepository.class);
    private final DemandService demandService = mock(DemandService.class);
    private SettlementService service;
    private DrEvent event;
    private SiteDrConfig config;

    @BeforeEach
    void setUp() {
        service = new SettlementService(drEventRepository, participationRepository, creditHistoryRepository,
                siteDrConfigRepository, demandService);
        Site site = mock(Site.class);
        when(site.getSiteUuid()).thenReturn(SITE);
        event = mock(DrEvent.class);
        when(event.getEventId()).thenReturn(EVENT_ID);
        when(event.getSite()).thenReturn(site);
        when(event.getEventStartDateTime()).thenReturn(START);
        when(event.getEventEndDateTime()).thenReturn(START.plusHours(1));
        when(event.getTargetReductionKw()).thenReturn(0.3);
        when(drEventRepository.findById(EVENT_ID)).thenReturn(Optional.of(event));
        when(drEventRepository.recordSettlement(eq(EVENT_ID), any(), any(), any(), any(), any(), any(), anyInt())).thenReturn(1);
        // 참여 줄을 먼저 만든다 (when(...) 안에서 다른 목을 만들면 Mockito 가 거부한다)
        List<DrEventParticipation> participations = List.of(participation(SECTION_A), participation(SECTION_B));
        when(participationRepository.findAllWithUserByEventId(EVENT_ID)).thenReturn(participations);
        config(1000, 1000, 1000, 1000);
    }

    private static DrEventParticipation participation(UUID sectionUuid) {
        Section section = mock(Section.class);
        when(section.getSectionUuid()).thenReturn(sectionUuid);
        DrEventParticipation participation = mock(DrEventParticipation.class);
        when(participation.getSection()).thenReturn(section);
        when(participation.getUser()).thenReturn(mock(Users.class));
        return participation;
    }

    private void config(int first, int streak, int perKw, int goal) {
        config = mock(SiteDrConfig.class);
        when(config.getCreditFirst()).thenReturn(first);
        when(config.getCreditStreak3()).thenReturn(streak);
        when(config.getCreditStreak6()).thenReturn(streak);
        when(config.getCreditStreak9()).thenReturn(streak);
        when(config.getCreditStreak12()).thenReturn(streak);
        when(config.getCreditPerKw()).thenReturn(perKw);
        // 단가는 발령할 때 이벤트에 저장된 값을 쓴다
        when(event.getCreditPerKw()).thenReturn(perKw);
        when(config.getCreditGoal()).thenReturn(goal);
        when(config.getCreditGoalStreak()).thenReturn(0);
        when(config.getBudgetCredit()).thenReturn(null);
        when(config.getOnetimeLimit()).thenReturn(null);
        when(siteDrConfigRepository.findById(SITE)).thenReturn(Optional.of(config));
        when(siteDrConfigRepository.findByIdForUpdate(SITE)).thenReturn(Optional.of(config));
    }

    /** 첫 참여 3,000 / 연속 3·6·9·12회 3,000·6,000·10,000·15,000 / 500원/kW / 목표 3,000 / 연속 목표 2,000 */
    private void planConfig() {
        config(3000, 0, 500, 3000);
        when(config.getCreditStreak3()).thenReturn(3000);
        when(config.getCreditStreak6()).thenReturn(6000);
        when(config.getCreditStreak9()).thenReturn(10000);
        when(config.getCreditStreak12()).thenReturn(15000);
        when(config.getCreditGoalStreak()).thenReturn(2000);
    }

    private DrEvent previousEvent(String settleStatusCode, Boolean goalAchieved) {
        DrEvent previous = mock(DrEvent.class);
        when(previous.getEventId()).thenReturn(6L);
        when(previous.getEventStatusCode()).thenReturn("ENDED");
        when(previous.getSettleStatusCode()).thenReturn(settleStatusCode);
        when(previous.getGoalAchieved()).thenReturn(goalAchieved);
        when(drEventRepository.findIdsBefore(SITE, START)).thenReturn(List.of(6L));
        when(drEventRepository.findById(6L)).thenReturn(Optional.of(previous));
        return previous;
    }

    private void notFirst() {
        when(participationRepository.findSectionUuidsWithEarlierParticipation(anyCollection(), eq(START)))
                .thenReturn(List.of(SECTION_A, SECTION_B));
    }

    private void measured(Double baselineKw, Double actualKw) {
        when(demandService.average5minKw(SITE, START.minusHours(1), START)).thenReturn(baselineKw);
        when(demandService.average5minKw(SITE, START, START.plusHours(1))).thenReturn(actualKw);
        samples(60, 60);
    }

    private void samples(int baseline, int campaign) {
        when(demandService.count1minSamples(SITE, START.minusHours(1), START)).thenReturn(baseline);
        when(demandService.count1minSamples(SITE, START, START.plusHours(1))).thenReturn(campaign);
    }

    private Map<String, List<Integer>> savedCredits(int expectedCount) {
        ArgumentCaptor<CreditHistory> captor = ArgumentCaptor.forClass(CreditHistory.class);
        verify(creditHistoryRepository, times(expectedCount)).save(captor.capture());
        return captor.getAllValues().stream().collect(Collectors.groupingBy(CreditHistory::getCreditTypeCode,
                Collectors.mapping(CreditHistory::getCreditAmount, Collectors.toList())));
    }

    @Test
    void 감축량을_세대가_나누고_목표_달성과_첫_참여_크레딧을_준다() {
        measured(2.0, 1.5); // 감축량 0.5kW ≥ 목표 0.3kW

        assertTrue(service.settle(EVENT_ID, NEXT_DAY));

        verify(drEventRepository).recordSettlement(eq(EVENT_ID), eq("DONE"), any(), eq(2.0), eq(1.5), eq(0.5), eq(true), eq(2));
        Map<String, List<Integer>> credits = savedCredits(6);
        assertEquals(List.of(250, 250), credits.get("REDUCTION")); // 0.5kW × 1,000원 ÷ 2세대
        assertEquals(List.of(1000, 1000), credits.get("GOAL"));
        assertEquals(List.of(1000, 1000), credits.get("FIRST"));
        assertFalse(credits.containsKey("STREAK"));
    }

    @Test
    void 목표에_못_미치면_목표_달성_크레딧은_없다() {
        measured(2.0, 1.8); // 감축량 0.2kW < 목표 0.3kW

        assertTrue(service.settle(EVENT_ID, NEXT_DAY));

        Map<String, List<Integer>> credits = savedCredits(4);
        assertEquals(List.of(100, 100), credits.get("REDUCTION"));
        assertFalse(credits.containsKey("GOAL"));
    }

    @Test
    void 계측값이_모자라면_확정하지_않고_미룬다() {
        measured(2.0, 1.5);
        samples(60, 47); // 캠페인 구간이 80%(48개)에 못 미친다

        assertFalse(service.settle(EVENT_ID, NEXT_DAY));

        verify(drEventRepository, never()).recordSettlement(any(), any(), any(), any(), any(), any(), any(), anyInt());
        verify(creditHistoryRepository, never()).save(any());
    }

    @Test
    void 기준_구간이_모자라도_미룬다() {
        measured(2.0, 1.5);
        samples(10, 60);

        assertFalse(service.settle(EVENT_ID, START.toLocalDate().plusDays(6)));
        verify(creditHistoryRepository, never()).save(any());
    }

    @Test
    void 값이_80퍼센트_들어왔으면_정산한다() {
        measured(2.0, 1.5);
        samples(48, 48);

        assertTrue(service.settle(EVENT_ID, NEXT_DAY));
        verify(drEventRepository).recordSettlement(eq(EVENT_ID), eq("DONE"), any(), eq(2.0), eq(1.5), eq(0.5), eq(true), eq(2));
    }

    @Test
    void 미뤘다가_값이_채워지면_정산한다() {
        measured(2.0, 1.5);
        samples(60, 12);
        assertFalse(service.settle(EVENT_ID, NEXT_DAY));

        samples(60, 60);
        assertTrue(service.settle(EVENT_ID, NEXT_DAY.plusDays(1)));
        assertEquals(List.of(250, 250), savedCredits(6).get("REDUCTION"));
    }

    @Test
    void 일주일이_지나도_모자라면_건너뜀으로_기록하고_참여_크레딧만_준다() {
        measured(2.0, 1.5);
        samples(60, 12);

        assertTrue(service.settle(EVENT_ID, START.toLocalDate().plusDays(7)));

        verify(drEventRepository).recordSettlement(eq(EVENT_ID), eq("SKIPPED"), any(), eq(2.0), isNull(), isNull(), isNull(), eq(2));
        Map<String, List<Integer>> credits = savedCredits(2);
        assertEquals(List.of(1000, 1000), credits.get("FIRST"));
    }

    @Test
    void 건물_설정이_없으면_확정하지_않는다() {
        measured(2.0, 1.5);
        when(siteDrConfigRepository.findByIdForUpdate(SITE)).thenReturn(Optional.empty());

        assertFalse(service.settle(EVENT_ID, NEXT_DAY));

        verify(drEventRepository, never()).recordSettlement(any(), any(), any(), any(), any(), any(), any(), anyInt());
        verify(creditHistoryRepository, never()).save(any());
    }

    @Test
    void 계측값이_없으면_건너뜀으로_기록하고_참여_크레딧만_준다() {
        measured(null, null);
        samples(0, 0);

        assertTrue(service.settle(EVENT_ID, START.toLocalDate().plusDays(7)));

        verify(drEventRepository).recordSettlement(eq(EVENT_ID), eq("SKIPPED"), any(), any(), any(), isNull(), isNull(), eq(2));
        Map<String, List<Integer>> credits = savedCredits(2);
        assertEquals(List.of(1000, 1000), credits.get("FIRST"));
    }

    @Test
    void 이미_정산한_캠페인은_다시_적립하지_않는다() {
        measured(2.0, 1.5);
        when(drEventRepository.recordSettlement(eq(EVENT_ID), any(), any(), any(), any(), any(), any(), anyInt())).thenReturn(0);

        assertFalse(service.settle(EVENT_ID, NEXT_DAY));
        verify(creditHistoryRepository, never()).save(any());
    }

    @Test
    void 연속_3회째_참여한_세대만_연속_참여_크레딧을_받는다() {
        measured(2.0, 2.0); // 감축량 0 → 감축 성과금 없음
        when(drEventRepository.findIdsBefore(SITE, START)).thenReturn(List.of(6L, 5L));
        when(participationRepository.findEventAndSectionIn(eq(List.of(6L, 5L)), anyCollection())).thenReturn(List.of(
                new Object[]{6L, SECTION_A}, new Object[]{6L, SECTION_B}, new Object[]{5L, SECTION_A}));
        when(participationRepository.findSectionUuidsWithEarlierParticipation(anyCollection(), eq(START)))
                .thenReturn(List.of(SECTION_A, SECTION_B));

        assertTrue(service.settle(EVENT_ID, NEXT_DAY));

        ArgumentCaptor<CreditHistory> captor = ArgumentCaptor.forClass(CreditHistory.class);
        verify(creditHistoryRepository, times(1)).save(captor.capture());
        assertEquals("STREAK", captor.getValue().getCreditTypeCode());
        assertEquals(SECTION_A, captor.getValue().getSection().getSectionUuid());
    }

    private DrEventParticipation joined(UUID sectionUuid) {
        DrEventParticipation participation = participation(sectionUuid);
        when(participation.getEvent()).thenReturn(event);
        return participation;
    }

    @Test
    void 참여하면_연속_참여_크레딧을_바로_지급_완료로_적립한다() {
        // 최근 두 캠페인에 이어서 참여 → 연속 3회째 크레딧 1,000원만 (첫 참여는 아니다)
        DrEventParticipation participation = joined(SECTION_A);
        when(drEventRepository.findIdsBefore(SITE, START)).thenReturn(List.of(6L, 5L, 4L, 3L));
        when(participationRepository.findEventAndSectionIn(eq(List.of(6L, 5L, 4L, 3L)), anyCollection())).thenReturn(List.of(
                new Object[]{6L, SECTION_A}, new Object[]{5L, SECTION_A}, new Object[]{3L, SECTION_A}));
        when(participationRepository.findSectionUuidsWithEarlierParticipation(anyCollection(), eq(START)))
                .thenReturn(List.of(SECTION_A));

        assertEquals(1000, service.creditParticipation(participation));

        ArgumentCaptor<CreditHistory> captor = ArgumentCaptor.forClass(CreditHistory.class);
        verify(creditHistoryRepository).save(captor.capture());
        assertEquals("STREAK", captor.getValue().getCreditTypeCode());
        assertEquals("PAID", captor.getValue().getCreditStatusCode());
        assertEquals(3, captor.getValue().getStreakCount());
        assertNotNull(captor.getValue().getPayDateTime());
        // 참여 줄은 앞 캠페인이 몇 개든 한 번만 읽는다
        verify(participationRepository, times(1)).findEventAndSectionIn(any(), any());
    }

    @Test
    void 한_번_빠진_뒤의_참여는_첫_참여가_아니면_적립할_것이_없다() {
        DrEventParticipation participation = joined(SECTION_A);
        when(drEventRepository.findIdsBefore(SITE, START)).thenReturn(List.of(6L, 5L, 4L));
        when(participationRepository.findEventAndSectionIn(any(), anyCollection())).thenReturn(List.of());
        when(participationRepository.findSectionUuidsWithEarlierParticipation(anyCollection(), eq(START)))
                .thenReturn(List.of(SECTION_A));

        assertEquals(0, service.creditParticipation(participation));
        verify(creditHistoryRepository, never()).save(any());
    }

    @Test
    void 첫_참여_크레딧은_참여할_때_적립하고_정산_때_다시_주지_않는다() {
        DrEventParticipation participation = joined(SECTION_A);
        config(500, 0, 1000, 0);

        assertEquals(500, service.creditParticipation(participation));
        ArgumentCaptor<CreditHistory> captor = ArgumentCaptor.forClass(CreditHistory.class);
        verify(creditHistoryRepository).save(captor.capture());
        assertEquals("FIRST", captor.getValue().getCreditTypeCode());

        // 두 세대 모두 참여할 때 이미 받았다 → 정산은 감축 성과금만 적립한다
        CreditHistory creditedA = credited(SECTION_A, "FIRST");
        CreditHistory creditedB = credited(SECTION_B, "FIRST");
        when(creditHistoryRepository.findAllByEvent_EventIdAndCreditTypeCodeIn(eq(EVENT_ID), anyCollection()))
                .thenReturn(List.of(creditedA, creditedB));
        measured(2.0, 1.5);

        assertTrue(service.settle(EVENT_ID, NEXT_DAY));

        verify(creditHistoryRepository, times(3)).save(captor.capture());
        List<CreditHistory> settled = captor.getAllValues().subList(2, 4);
        assertTrue(settled.stream().allMatch(credit -> "REDUCTION".equals(credit.getCreditTypeCode())));
        assertTrue(settled.stream().allMatch(credit -> "SETTLING".equals(credit.getCreditStatusCode())));
    }

    private static CreditHistory credited(UUID sectionUuid, String creditTypeCode) {
        Section section = mock(Section.class);
        when(section.getSectionUuid()).thenReturn(sectionUuid);
        CreditHistory credit = mock(CreditHistory.class);
        when(credit.getSection()).thenReturn(section);
        when(credit.getCreditTypeCode()).thenReturn(creditTypeCode);
        return credit;
    }

    @Test
    void 참여_크레딧도_일회성_지급_한도를_넘지_않는다() {
        DrEventParticipation participation = joined(SECTION_A);
        config(3000, 0, 500, 0);
        when(config.getOnetimeLimit()).thenReturn(10000L);
        when(creditHistoryRepository.sumOnetimeAmountByPlace(SITE)).thenReturn(9000L);

        assertEquals(1000, service.creditParticipation(participation));
    }

    @Test
    void 발령이_취소되면_참여할_때_준_크레딧을_거둔다() {
        when(creditHistoryRepository.deleteByEventAndTypes(eq(EVENT_ID), anyCollection())).thenReturn(2);

        assertEquals(2, service.revokeParticipationCredits(EVENT_ID));
        verify(creditHistoryRepository).deleteByEventAndTypes(EVENT_ID, List.of("FIRST", "STREAK"));
    }

    @Test
    void 금액이_0인_종류는_적립하지_않는다() {
        config(0, 0, 1000, 0);
        measured(2.0, 1.5);

        assertTrue(service.settle(EVENT_ID, NEXT_DAY));

        Map<String, List<Integer>> credits = savedCredits(2);
        assertEquals(List.of(250, 250), credits.get("REDUCTION"));
    }
    @Test
    void 캠페인_시간이_달라도_감축_성과금은_같다() {
        planConfig();
        when(event.getEventEndDateTime()).thenReturn(START.plusMinutes(30));
        when(demandService.average5minKw(SITE, START.minusHours(1), START)).thenReturn(4.0);
        when(demandService.average5minKw(SITE, START, START.plusMinutes(30))).thenReturn(2.0);
        when(demandService.count1minSamples(SITE, START.minusHours(1), START)).thenReturn(60);
        when(demandService.count1minSamples(SITE, START, START.plusMinutes(30))).thenReturn(30);
        notFirst();

        assertTrue(service.settle(EVENT_ID, NEXT_DAY));

        // 30분 캠페인이어도 감축량 2kW × 500원 ÷ 2세대 = 500원 (시간을 곱하지 않는다)
        Map<String, List<Integer>> credits = savedCredits(4);
        assertEquals(List.of(500, 500), credits.get("REDUCTION"));
        assertEquals(List.of(3000, 3000), credits.get("GOAL"));
    }

    @Test
    void 직전_캠페인도_목표를_달성했으면_연속_목표_달성금을_더_준다() {
        planConfig();
        measured(2.0, 1.5);
        notFirst();
        previousEvent("DONE", true);

        assertTrue(service.settle(EVENT_ID, NEXT_DAY));

        Map<String, List<Integer>> credits = savedCredits(6);
        assertEquals(List.of(3000, 3000), credits.get("GOAL"));
        assertEquals(List.of(2000, 2000), credits.get("GOAL_STREAK"));
    }

    @Test
    void 직전_캠페인이_목표_미달이었거나_계측값_부족이면_연속_목표_달성금은_없다() {
        planConfig();
        measured(2.0, 1.5);
        notFirst();
        previousEvent("DONE", false);
        assertTrue(service.settle(EVENT_ID, NEXT_DAY));
        assertFalse(savedCredits(4).containsKey("GOAL_STREAK"));
    }

    @Test
    void 계측값_부족으로_마감된_직전_캠페인은_목표_달성으로_보지_않는다() {
        planConfig();
        measured(2.0, 1.5);
        notFirst();
        previousEvent("SKIPPED", null);
        assertTrue(service.settle(EVENT_ID, NEXT_DAY));
        assertFalse(savedCredits(4).containsKey("GOAL_STREAK"));
    }

    @Test
    void 이번에_목표를_달성하지_못하면_연속_목표_달성금은_없다() {
        planConfig();
        measured(2.0, 1.8);
        notFirst();
        previousEvent("DONE", true);

        assertTrue(service.settle(EVENT_ID, NEXT_DAY));

        Map<String, List<Integer>> credits = savedCredits(2);
        assertEquals(List.of(50, 50), credits.get("REDUCTION")); // 0.2kWh × 500원 ÷ 2세대
    }

    @Test
    void 직전_캠페인이_아직_정산_전이면_미룬다() {
        planConfig();
        measured(2.0, 1.5);
        previousEvent("WAITING", null);

        assertFalse(service.settle(EVENT_ID, NEXT_DAY));

        verify(drEventRepository, never()).recordSettlement(any(), any(), any(), any(), any(), any(), any(), anyInt());
        verify(creditHistoryRepository, never()).save(any());
    }

    @Test
    void 연속_6회째는_6회_금액을_주고_연속_횟수를_남긴다() {
        planConfig();
        measured(2.0, 2.0);
        notFirst();
        // A 는 앞선 다섯 캠페인에 모두 참여(6회째), B 는 앞선 두 캠페인에 참여(3회째)
        List<Long> previousIds = List.of(6L, 5L, 4L, 3L, 2L);
        when(drEventRepository.findIdsBefore(SITE, START)).thenReturn(previousIds);
        when(participationRepository.findEventAndSectionIn(eq(previousIds), anyCollection())).thenReturn(List.of(
                new Object[]{6L, SECTION_A}, new Object[]{5L, SECTION_A}, new Object[]{4L, SECTION_A},
                new Object[]{3L, SECTION_A}, new Object[]{2L, SECTION_A},
                new Object[]{6L, SECTION_B}, new Object[]{5L, SECTION_B}));

        assertTrue(service.settle(EVENT_ID, NEXT_DAY));

        ArgumentCaptor<CreditHistory> captor = ArgumentCaptor.forClass(CreditHistory.class);
        verify(creditHistoryRepository, times(2)).save(captor.capture());
        Map<UUID, CreditHistory> bySection = captor.getAllValues().stream()
                .collect(Collectors.toMap(c -> c.getSection().getSectionUuid(), c -> c));
        assertEquals(6000, bySection.get(SECTION_A).getCreditAmount());
        assertEquals(6, bySection.get(SECTION_A).getStreakCount());
        assertEquals(3000, bySection.get(SECTION_B).getCreditAmount());
        assertEquals(3, bySection.get(SECTION_B).getStreakCount());
    }

    @Test
    void 한_번_받은_연속_참여_단계는_다시_주지_않는다() {
        planConfig();
        measured(2.0, 2.0);
        notFirst();
        // 두 세대 모두 연속 3회째. A 는 3회 단계를 이미 받았다
        when(drEventRepository.findIdsBefore(SITE, START)).thenReturn(List.of(6L, 5L));
        when(participationRepository.findEventAndSectionIn(eq(List.of(6L, 5L)), anyCollection())).thenReturn(List.of(
                new Object[]{6L, SECTION_A}, new Object[]{5L, SECTION_A}, new Object[]{6L, SECTION_B}, new Object[]{5L, SECTION_B}));
        when(creditHistoryRepository.findStreakCountsPaid(anyCollection())).thenReturn(List.<Object[]>of(new Object[]{SECTION_A, 3}));

        assertTrue(service.settle(EVENT_ID, NEXT_DAY));

        ArgumentCaptor<CreditHistory> captor = ArgumentCaptor.forClass(CreditHistory.class);
        verify(creditHistoryRepository, times(1)).save(captor.capture());
        assertEquals("STREAK", captor.getValue().getCreditTypeCode());
        assertEquals(SECTION_B, captor.getValue().getSection().getSectionUuid());
    }

    @Test
    void 총_예산이_모자라면_그_회차의_금액을_같은_비율로_줄인다() {
        planConfig();
        measured(2.0, 1.5); // 세대당 감축 성과금 125 + 목표 달성금 3,000 + 첫 참여 3,000 = 6,125원, 두 세대 12,250원
        when(config.getBudgetCredit()).thenReturn(5_000_000L);
        when(creditHistoryRepository.sumAmountByPlace(SITE)).thenReturn(4_993_875L); // 남은 예산 6,125원 (절반)

        assertTrue(service.settle(EVENT_ID, NEXT_DAY));

        Map<String, List<Integer>> credits = savedCredits(6);
        assertEquals(List.of(62, 62), credits.get("REDUCTION"));
        assertEquals(List.of(1500, 1500), credits.get("GOAL"));
        assertEquals(List.of(1500, 1500), credits.get("FIRST"));
    }

    @Test
    void 총_예산이_남아_있지_않으면_적립하지_않고_정산만_기록한다() {
        planConfig();
        measured(2.0, 1.5);
        when(config.getBudgetCredit()).thenReturn(5_000_000L);
        when(creditHistoryRepository.sumAmountByPlace(SITE)).thenReturn(5_000_000L);

        assertTrue(service.settle(EVENT_ID, NEXT_DAY));

        verify(drEventRepository).recordSettlement(eq(EVENT_ID), eq("DONE"), any(), eq(2.0), eq(1.5), eq(0.5), eq(true), eq(2));
        verify(creditHistoryRepository, never()).save(any());
    }

    @Test
    void 일회성_지급_한도가_모자라면_첫_참여_크레딧만_줄인다() {
        planConfig();
        measured(2.0, 1.5);
        when(config.getOnetimeLimit()).thenReturn(1_000_000L);
        when(creditHistoryRepository.sumOnetimeAmountByPlace(SITE)).thenReturn(997_000L); // 남은 한도 3,000원

        assertTrue(service.settle(EVENT_ID, NEXT_DAY));

        Map<String, List<Integer>> credits = savedCredits(6);
        assertEquals(List.of(1500, 1500), credits.get("FIRST"));
        assertEquals(List.of(3000, 3000), credits.get("GOAL"));
        assertEquals(List.of(125, 125), credits.get("REDUCTION"));
    }

    @Test
    void 정산_전_예상_금액은_우리_세대가_실제로_받는_금액과_같고_저장하지_않는다() {
        planConfig();
        when(participationRepository.findEventsToSettle(SECTION_A)).thenReturn(List.of(event));
        when(demandService.count1minSamples(any(), any(), any())).thenReturn(60);
        when(demandService.average5minKw(SITE, START.minusHours(1), START)).thenReturn(3.0);
        when(demandService.average5minKw(SITE, START, START.plusHours(1))).thenReturn(2.6);

        List<SettlementService.CreditPreview> previews = service.previewCredits(SECTION_A);

        assertEquals(1, previews.size());
        assertEquals(0.4, previews.get(0).reductionKw());
        // 감축 성과금 0.4kWh × 500원 ÷ 2세대 = 100원, 목표 달성금 3,000원, 첫 참여 3,000원
        assertEquals(6100, previews.get(0).amount());
        verify(creditHistoryRepository, never()).save(any());

        assertTrue(service.settle(EVENT_ID, NEXT_DAY));
        ArgumentCaptor<CreditHistory> saved = ArgumentCaptor.forClass(CreditHistory.class);
        verify(creditHistoryRepository, times(6)).save(saved.capture());
        assertEquals(6100, saved.getAllValues().stream()
                .filter(credit -> SECTION_A.equals(credit.getSection().getSectionUuid()))
                .mapToInt(CreditHistory::getCreditAmount).sum());
    }

    @Test
    void 계측값이_모자라면_예상_금액은_참여_크레딧만이고_감축량은_비어_있다() {
        planConfig();
        when(participationRepository.findEventsToSettle(SECTION_A)).thenReturn(List.of(event));

        SettlementService.CreditPreview preview = service.previewCredits(SECTION_A).get(0);

        assertEquals(3000, preview.amount());
        assertEquals(null, preview.reductionKw());
    }

    @Test
    void 정산_전_예상_감축량은_정산이_기록하는_값과_같고_저장하지_않는다() {
        when(demandService.count1minSamples(any(), any(), any())).thenReturn(60);
        when(demandService.average5minKw(SITE, START.minusHours(1), START)).thenReturn(3.0);
        when(demandService.average5minKw(SITE, START, START.plusHours(1))).thenReturn(2.6);

        SettlementCalculator.Result preview = service.previewReduction(event);

        assertEquals(new SettlementCalculator.Result(3.0, 2.6, 0.4, true), preview);
        verify(drEventRepository, never()).recordSettlement(any(), any(), any(), any(), any(), any(), any(), anyInt());

        assertTrue(service.settle(EVENT_ID, NEXT_DAY));
        verify(drEventRepository).recordSettlement(eq(EVENT_ID), eq("DONE"), any(), eq(3.0), eq(2.6), eq(0.4), eq(true), eq(2));
    }

    @Test
    void 계측값이_모자라면_예상_감축량은_비어_있다() {
        when(demandService.count1minSamples(any(), any(), any())).thenReturn(10);

        assertEquals(false, service.previewReduction(event).measured());
    }
}
