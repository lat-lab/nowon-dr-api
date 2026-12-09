package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.CreditHistory;
import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.domain.DrEventParticipation;
import com.companywe.communitydr.api.domain.SiteDrConfig;
import com.companywe.communitydr.api.repository.CreditHistoryRepository;
import com.companywe.communitydr.api.repository.DrEventParticipationRepository;
import com.companywe.communitydr.api.repository.DrEventRepository;
import com.companywe.communitydr.api.repository.SiteDrConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * 캠페인 정산과 크레딧 적립. 첫 참여·연속 참여 크레딧은 참여할 때 바로 적립하고,
 * 감축 성과금·목표 달성금은 끝난 다음 날 02:00 정산 때 적립한다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SettlementService {
    /** 참여할 때 바로 주는 크레딧 */
    private static final List<String> PARTICIPATION_TYPES = List.of(CommCd.CrdtTyp.FIRST, CommCd.CrdtTyp.STREAK);

    private final DrEventRepository drEventRepository;
    private final DrEventParticipationRepository drEventParticipationRepository;
    private final CreditHistoryRepository creditHistoryRepository;
    private final SiteDrConfigRepository siteDrConfigRepository;
    private final DemandService demandService;

    /** 기준 구간과 캠페인 구간 모두 1분 값이 이 비율 이상 들어와야 감축량을 확정한다 */
    @Value("${cdr.settle-min-coverage:0.8}")
    private double minCoverage = 0.8;

    /** 계측값이 모자란 캠페인을 다시 보는 기간 (끝난 날부터, 일). 보충 수집 기간(cdr.meter.backfill-days)에 맞춘다 */
    @Value("${cdr.settle-wait-days:7}")
    private int waitDays = 7;

    /** 끝난 날이 today 보다 앞인 정산 전 캠페인. 밀린 것과 계측값이 모자라 미룬 것도 함께 나온다 */
    public List<DrEvent> findToSettle(LocalDate today) {
        return drEventRepository.findAllByEventStatusCodeAndSettleStatusCodeAndEventEndDateTimeLessThanOrderByEventStartDateTimeAsc(
                CommCd.EvtStat.ENDED, CommCd.SettleStat.WAITING, today.atStartOfDay());
    }

    /**
     * 정산: 감축량을 확정하고, 참여 세대별 크레딧을 계산해 한도에 맞춘 뒤 "정산 중"으로 적립한다 (크레딧은 세대 단위).
     * 직전 캠페인이 정산 전이면 미룬다 (연속 목표 달성과 한도를 순서대로 보기 위해서다).
     * 계측값이 모자라면 미루고, 끝난 날부터 waitDays 일이 지나도 모자라면 SKIPPED 로 마감한다 (감축 성과금·목표 달성금 없음).
     * 첫 참여·연속 참여 크레딧은 참여할 때 이미 적립했으므로, 그때 받지 못한 세대에만 준다.
     * @return 이번 실행이 정산했으면 true
     */
    @Transactional
    public boolean settle(Long eventId, LocalDate today) {
        DrEvent event = drEventRepository.findById(eventId).orElseThrow();
        UUID siteUuid = event.getSite().getSiteUuid();
        LocalDateTime end = event.getEventEndDateTime();

        // 줄을 잠가 두어, 같은 건물의 가입 크레딧 적립과 한도 계산이 겹치지 않게 한다
        SiteDrConfig config = siteDrConfigRepository.findByIdForUpdate(siteUuid).orElse(null);
        if (config == null) {
            log.warn("[event] {}차 정산 미룸: 건물 설정(dr_place_config)이 없습니다", eventId);
            return false;
        }

        DrEvent previous = previousEvent(event);
        if (previous != null && CommCd.EvtStat.ENDED.equals(previous.getEventStatusCode())
                && CommCd.SettleStat.WAITING.equals(previous.getSettleStatusCode())) {
            log.info("[event] {}차 정산 미룸: 직전 캠페인({}차)이 아직 정산 전입니다", eventId, previous.getEventId());
            return false;
        }

        SettlementCalculator.Result result = measure(event);
        if (!result.measured() && today.isBefore(end.toLocalDate().plusDays(waitDays))) {
            log.info("[event] {}차 정산 미룸: 계측값이 모자랍니다. 보충 수집 뒤 다시 봅니다", eventId);
            return false;
        }
        List<DrEventParticipation> participations = drEventParticipationRepository.findAllWithUserByEventId(eventId);

        // 종료됐고 정산 전인 캠페인일 때만 기록된다. 0 이면 다른 실행이 이미 정산한 것이다
        String settleStatusCode = result.measured() ? CommCd.SettleStat.DONE : CommCd.SettleStat.SKIPPED;
        if (drEventRepository.recordSettlement(eventId, settleStatusCode, LocalDateTime.now(), result.baselineKw(),
                result.actualKw(), result.reductionKw(), result.goalAchieved(), participations.size()) != 1) {
            return false;
        }

        if (participations.isEmpty()) {
            log.info("[event] {}차 정산({}): 감축량 {} kW, 참여 세대 없음", eventId, settleStatusCode, result.reductionKw());
            return true;
        }

        List<PendingCredit> credits = calculateCredits(event, config, result, previous, participations);
        long planned = credits.stream().mapToLong(PendingCredit::amount).sum();
        credits = capToLimits(credits, config, siteUuid);
        long saved = credits.stream().mapToLong(PendingCredit::amount).sum();
        credits.forEach(credit -> saveCredit(credit, event, CommCd.CrdtStat.SETTLING, null));

        if (saved < planned) {
            log.warn("[event] {}차 정산: 지급 한도가 모자라 {}원 중 {}원만 적립했습니다", eventId, planned, saved);
        }
        log.info("[event] {}차 정산({}): 기준값 {} kW − 실제 {} kW = 감축량 {} kW, 목표 달성 {}, 참여 {}세대, 세대당 감축 성과금 {}원, 적립 합계 {}원",
                eventId, settleStatusCode, result.baselineKw(), result.actualKw(), result.reductionKw(),
                result.goalAchieved(), participations.size(), reductionCredit(event, config, result, participations.size()), saved);
        return true;
    }

    /** 정산 전 캠페인의 예상 감축량 (운영자 이벤트 이력). 정산과 같은 계산이며 저장하지 않는다 */
    public SettlementCalculator.Result previewReduction(DrEvent event) {
        return measure(event);
    }

    private SettlementCalculator.Result measure(DrEvent event) {
        UUID siteUuid = event.getSite().getSiteUuid();
        LocalDateTime start = event.getEventStartDateTime();
        return SettlementCalculator.calculate(
                measuredAverageKw(event.getEventId(), siteUuid, start.minusHours(1), start),
                measuredAverageKw(event.getEventId(), siteUuid, start, event.getEventEndDateTime()),
                event.getTargetReductionKw());
    }

    /** 정산 전 캠페인의 예상 크레딧 (크레딧 화면의 "정산 예정"). reductionKw 는 계측값이 모자라면 null */
    public record CreditPreview(Long eventId, LocalDate eventDate, int amount, Double reductionKw) {}

    /** 세대가 참여했고 끝났지만 정산 전인 캠페인의 예상 크레딧 (최근 것부터). 정산과 같은 계산이며 저장하지 않는다 */
    public List<CreditPreview> previewCredits(UUID sectionUuid) {
        return drEventParticipationRepository.findEventsToSettle(sectionUuid).stream()
                .map(event -> preview(event, sectionUuid))
                .toList();
    }

    private CreditPreview preview(DrEvent event, UUID sectionUuid) {
        UUID siteUuid = event.getSite().getSiteUuid();
        LocalDateTime end = event.getEventEndDateTime();
        SettlementCalculator.Result result = measure(event);
        int amount = siteDrConfigRepository.findById(siteUuid)
                .map(config -> capToLimits(calculateCredits(event, config, result, previousEvent(event),
                        drEventParticipationRepository.findAllWithUserByEventId(event.getEventId())), config, siteUuid))
                .orElse(List.of()).stream()
                .filter(credit -> credit.participation().getSection().getSectionUuid().equals(sectionUuid))
                .mapToInt(PendingCredit::amount).sum();
        return new CreditPreview(event.getEventId(), end.toLocalDate(), amount, result.reductionKw());
    }

    /** 세대당 감축 성과금 (원). 계측값이 모자라면 0. 단가는 발령할 때 정한 값이고, 없으면 건물 설정의 기본값 */
    private static int reductionCredit(DrEvent event, SiteDrConfig config, SettlementCalculator.Result result, int participantCount) {
        if (!result.measured()) return 0;
        Integer creditPerKw = event.getCreditPerKw() != null ? event.getCreditPerKw() : config.getCreditPerKw();
        return SettlementCalculator.reductionCredit(result.reductionKw(), amount(creditPerKw), participantCount);
    }

    /**
     * 참여하자마자 주는 크레딧(첫 참여 + 연속 참여)을 한도에 맞춰 바로 지급 완료로 적립한다 (가입 크레딧과 같다).
     * @return 적립한 금액 (원)
     */
    @Transactional
    public int creditParticipation(DrEventParticipation participation) {
        DrEvent event = participation.getEvent();
        UUID siteUuid = event.getSite().getSiteUuid();
        // 줄을 잠가 두어, 같은 건물의 다른 적립과 한도 계산이 겹치지 않게 한다
        SiteDrConfig config = siteDrConfigRepository.findByIdForUpdate(siteUuid).orElse(null);
        if (config == null) return 0;

        List<PendingCredit> credits = capToLimits(participationCredits(event, config, List.of(participation)), config, siteUuid);
        LocalDateTime now = LocalDateTime.now();
        credits.forEach(credit -> saveCredit(credit, event, CommCd.CrdtStat.PAID, now));
        int saved = credits.stream().mapToInt(PendingCredit::amount).sum();
        if (saved > 0) {
            log.info("[event] {}차 참여 크레딧 {}원 적립 (세대 {})", event.getEventId(), saved,
                    participation.getSection().getSectionUuid());
        }
        return saved;
    }

    /** 발령이 취소되면 참여할 때 준 크레딧을 거둔다. @return 지운 줄 수 */
    @Transactional
    public int revokeParticipationCredits(Long eventId) {
        return creditHistoryRepository.deleteByEventAndTypes(eventId, PARTICIPATION_TYPES);
    }

    /** 참여 세대별 크레딧 (한도를 보기 전). 금액이 0 인 종류는 빠진다 */
    private List<PendingCredit> calculateCredits(DrEvent event, SiteDrConfig config, SettlementCalculator.Result result,
                                                 DrEvent previous, List<DrEventParticipation> participations) {
        boolean goalAchieved = Boolean.TRUE.equals(result.goalAchieved());
        int reductionCredit = reductionCredit(event, config, result, participations.size());
        int goalCredit = goalAchieved ? amount(config.getCreditGoal()) : 0;
        // 연속 목표 달성금: 직전 캠페인도 목표를 달성했을 때 (계측값 부족으로 마감된 캠페인은 달성으로 보지 않는다)
        int goalStreakCredit = goalAchieved && previous != null && Boolean.TRUE.equals(previous.getGoalAchieved())
                ? amount(config.getCreditGoalStreak()) : 0;
        Map<UUID, List<PendingCredit>> participationCredits = participationCredits(event, config, participations).stream()
                .collect(Collectors.groupingBy(credit -> credit.participation().getSection().getSectionUuid()));

        List<PendingCredit> credits = new ArrayList<>();
        for (DrEventParticipation participation : participations) {
            credits.add(new PendingCredit(participation, CommCd.CrdtTyp.REDUCTION, reductionCredit, null));
            credits.add(new PendingCredit(participation, CommCd.CrdtTyp.GOAL, goalCredit, null));
            credits.add(new PendingCredit(participation, CommCd.CrdtTyp.GOAL_STREAK, goalStreakCredit, null));
            credits.addAll(participationCredits.getOrDefault(participation.getSection().getSectionUuid(), List.of()));
        }
        credits.removeIf(credit -> credit.amount() <= 0);
        return credits;
    }

    /** 참여만으로 받는 크레딧: 첫 참여 + 연속 참여 (한도를 보기 전). 이 캠페인에서 이미 받은 종류는 빠진다 */
    private List<PendingCredit> participationCredits(DrEvent event, SiteDrConfig config, List<DrEventParticipation> participations) {
        int firstCredit = amount(config.getCreditFirst());
        List<UUID> sectionUuids = participations.stream().map(p -> p.getSection().getSectionUuid()).toList();
        Set<UUID> firstSections = firstCredit > 0 ? firstSections(event, sectionUuids) : Set.of();
        Map<UUID, StreakReward> streakRewards = streakRewards(event, config, sectionUuids);
        Set<String> credited = creditHistoryRepository
                .findAllByEvent_EventIdAndCreditTypeCodeIn(event.getEventId(), PARTICIPATION_TYPES).stream()
                .map(credit -> creditedKey(credit.getSection().getSectionUuid(), credit.getCreditTypeCode()))
                .collect(Collectors.toSet());

        List<PendingCredit> credits = new ArrayList<>();
        for (DrEventParticipation participation : participations) {
            UUID sectionUuid = participation.getSection().getSectionUuid();
            if (firstSections.contains(sectionUuid) && !credited.contains(creditedKey(sectionUuid, CommCd.CrdtTyp.FIRST))) {
                credits.add(new PendingCredit(participation, CommCd.CrdtTyp.FIRST, firstCredit, null));
            }
            StreakReward streakReward = streakRewards.get(sectionUuid);
            if (streakReward != null && !credited.contains(creditedKey(sectionUuid, CommCd.CrdtTyp.STREAK))) {
                credits.add(new PendingCredit(participation, CommCd.CrdtTyp.STREAK, streakReward.amount(), streakReward.count()));
            }
        }
        credits.removeIf(credit -> credit.amount() <= 0);
        return credits;
    }

    private static String creditedKey(UUID sectionUuid, String creditTypeCode) {
        return sectionUuid + ":" + creditTypeCode;
    }

    /** streakCount 는 연속 참여 크레딧일 때만 있다 */
    private record PendingCredit(DrEventParticipation participation, String typeCode, int amount, Integer streakCount) {
        PendingCredit withAmount(int amount) {
            return new PendingCredit(participation, typeCode, amount, streakCount);
        }
    }

    /** 한도: 일회성 지급 한도(회원가입 + 첫 참여)를 먼저, 총 예산을 마지막에 본다. 모자라면 해당하는 줄을 같은 비율로 줄인다 */
    private List<PendingCredit> capToLimits(List<PendingCredit> credits, SiteDrConfig config, UUID siteUuid) {
        if (credits.isEmpty()) return credits;
        List<PendingCredit> capped = new ArrayList<>(credits);
        if (config.getOnetimeLimit() != null) {
            long remaining = config.getOnetimeLimit() - creditHistoryRepository.sumOnetimeAmountByPlace(siteUuid);
            capInPlace(capped, remaining, credit -> CommCd.CrdtTyp.FIRST.equals(credit.typeCode()));
        }
        if (config.getBudgetCredit() != null) {
            long remaining = config.getBudgetCredit() - creditHistoryRepository.sumAmountByPlace(siteUuid);
            capInPlace(capped, remaining, credit -> true);
        }
        capped.removeIf(credit -> credit.amount() <= 0);
        return capped;
    }

    private static void capInPlace(List<PendingCredit> credits, long remaining, Predicate<PendingCredit> target) {
        List<Integer> indexes = new ArrayList<>();
        for (int i = 0; i < credits.size(); i++) {
            if (target.test(credits.get(i))) indexes.add(i);
        }
        int[] amounts = indexes.stream().mapToInt(i -> credits.get(i).amount()).toArray();
        int[] cappedAmounts = SettlementCalculator.capToLimit(amounts, remaining);
        for (int i = 0; i < indexes.size(); i++) {
            credits.set(indexes.get(i), credits.get(indexes.get(i)).withAmount(cappedAmounts[i]));
        }
    }

    /** 직전 캠페인: 같은 건물에서 먼저 시작한 것(취소 제외) 중 가장 최근. 없으면 null */
    private DrEvent previousEvent(DrEvent event) {
        List<Long> previousEventIds = drEventRepository.findIdsBefore(
                event.getSite().getSiteUuid(), event.getEventStartDateTime());
        if (previousEventIds.isEmpty()) return null;
        return drEventRepository.findById(previousEventIds.get(0)).orElse(null);
    }

    /** 구간의 5분 값 평균 (kW). 1분 값이 기준 비율에 못 미치면 null (일부만으로 평균을 내지 않는다) */
    private Double measuredAverageKw(Long eventId, UUID siteUuid, LocalDateTime from, LocalDateTime to) {
        long minutes = Duration.between(from, to).toMinutes();
        int samples = demandService.count1minSamples(siteUuid, from, to);
        // 곱셈 오차로 딱 맞는 개수가 모자라게 나오지 않게 여유를 둔다
        if (samples + 1e-9 < minutes * minCoverage) {
            log.info("[event] {}차 계측값 부족: {} ~ {} 의 1분 값 {}/{}개", eventId, from, to, samples, minutes);
            return null;
        }
        return demandService.average5minKw(siteUuid, from, to);
    }

    private record StreakReward(int count, int amount) {}

    /** 연속 참여 크레딧을 받는 세대: 연속 횟수가 3·6·9회이거나 12회부터 3회마다. 한 번 받은 단계는 다시 세어 이르러도 주지 않는다 */
    private Map<UUID, StreakReward> streakRewards(DrEvent event, SiteDrConfig config, Collection<UUID> sectionUuids) {
        if (sectionUuids.isEmpty() || !hasStreakCredit(config)) return Map.of();
        Map<UUID, StreakReward> rewards = new HashMap<>();
        streakCounts(event, sectionUuids).forEach((sectionUuid, count) -> {
            int credit = SettlementCalculator.streakCredit(count, config.getCreditStreak3(), config.getCreditStreak6(),
                    config.getCreditStreak9(), config.getCreditStreak12());
            if (credit > 0) rewards.put(sectionUuid, new StreakReward(count, credit));
        });
        if (rewards.isEmpty()) return rewards;

        for (Object[] row : creditHistoryRepository.findStreakCountsPaid(new ArrayList<>(rewards.keySet()))) {
            StreakReward reward = rewards.get((UUID) row[0]);
            if (reward != null && row[1] != null && ((Number) row[1]).intValue() == reward.count()) {
                rewards.remove((UUID) row[0]);
            }
        }
        return rewards;
    }

    private static boolean hasStreakCredit(SiteDrConfig config) {
        return amount(config.getCreditStreak3()) > 0 || amount(config.getCreditStreak6()) > 0
                || amount(config.getCreditStreak9()) > 0 || amount(config.getCreditStreak12()) > 0;
    }

    /** 첫 참여인 세대: 먼저 시작한 캠페인(취소 제외)에 참여한 적이 없다 */
    private Set<UUID> firstSections(DrEvent event, Collection<UUID> sectionUuids) {
        Set<UUID> firstSections = new HashSet<>(sectionUuids);
        if (firstSections.isEmpty()) return firstSections;
        firstSections.removeAll(drEventParticipationRepository
                .findSectionUuidsWithEarlierParticipation(sectionUuids, event.getEventStartDateTime()));
        return firstSections;
    }

    /** 이 캠페인까지 연속 참여 횟수 (이 캠페인 포함). 먼저 시작한 캠페인(취소 제외)을 최근 것부터 거슬러 올라가며 빠진 데서 멈춘다 */
    private Map<UUID, Integer> streakCounts(DrEvent event, Collection<UUID> sectionUuids) {
        Map<UUID, Integer> counts = new HashMap<>();
        sectionUuids.forEach(sectionUuid -> counts.put(sectionUuid, 1));
        if (sectionUuids.isEmpty()) return counts;

        List<Long> previousEventIds = drEventRepository.findIdsBefore(
                event.getSite().getSiteUuid(), event.getEventStartDateTime());
        if (previousEventIds.isEmpty()) return counts;

        // 참여 줄은 한 번에 읽는다 (주민 메인이 분마다 예상 크레딧을 내므로 캠페인마다 조회하지 않는다)
        Map<Long, Set<UUID>> joinedByEvent = new HashMap<>();
        for (Object[] row : drEventParticipationRepository.findEventAndSectionIn(previousEventIds, sectionUuids)) {
            joinedByEvent.computeIfAbsent((Long) row[0], eventId -> new HashSet<>()).add((UUID) row[1]);
        }
        Set<UUID> continuing = new HashSet<>(sectionUuids);
        for (Long previousEventId : previousEventIds) {
            if (continuing.isEmpty()) break;
            continuing.retainAll(joinedByEvent.getOrDefault(previousEventId, Set.of()));
            continuing.forEach(sectionUuid -> counts.merge(sectionUuid, 1, Integer::sum));
        }
        return counts;
    }

    /** paidDateTime 이 있으면 바로 지급 완료로 넣는 것이고, 크레딧 날짜도 그날이다 */
    private void saveCredit(PendingCredit credit, DrEvent event, String creditStatusCode, LocalDateTime paidDateTime) {
        creditHistoryRepository.save(CreditHistory.builder()
                .section(credit.participation().getSection())
                .user(credit.participation().getUser())
                .event(event)
                .creditTypeCode(credit.typeCode())
                .creditAmount(credit.amount())
                .creditStatusCode(creditStatusCode)
                .creditDate(paidDateTime != null ? paidDateTime.toLocalDate() : event.getEventEndDateTime().toLocalDate())
                .confirmDateTime(paidDateTime)
                .payDateTime(paidDateTime)
                .streakCount(credit.streakCount())
                .build());
    }

    private static int amount(Integer value) {
        return value == null ? 0 : value;
    }
}
