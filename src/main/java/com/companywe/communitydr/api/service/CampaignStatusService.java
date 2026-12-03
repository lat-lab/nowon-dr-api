package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.domain.DrEventParticipation;
import com.companywe.communitydr.api.domain.DrEventParticipationGuide;
import com.companywe.communitydr.api.domain.DrGuide;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.dto.CampaignStatusDto;
import com.companywe.communitydr.api.repository.DrEventParticipationGuideRepository;
import com.companywe.communitydr.api.repository.DrEventParticipationRepository;
import com.companywe.communitydr.api.repository.DrEventRepository;
import com.companywe.communitydr.api.repository.DrGuideRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/** 메인 화면의 절전 캠페인 상태. 진행 중인 캠페인이 있으면 그것을, 없으면 가장 가까운 예정 캠페인을 보여 준다 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CampaignStatusService {
    private final DrEventRepository drEventRepository;
    private final DrEventParticipationRepository drEventParticipationRepository;
    private final DrEventParticipationGuideRepository drEventParticipationGuideRepository;
    private final DrGuideRepository drGuideRepository;
    private final DemandService demandService;
    private final SettlementService settlementService;

    /** member 는 참여자면 본인 계정(우리 세대의 참여 여부와 실천 체크를 채운다), 운영자면 null(참여 세대 목록을 채운다) */
    public CampaignStatusDto getStatus(UUID siteUuid, Users member, LocalDateTime now) {
        List<DrEvent> events = drEventRepository.findAllBySite_SiteUuidAndEventStatusCodeInOrderByEventStartDateTimeAsc(
                siteUuid, List.of(CommCd.EvtStat.PLANNED, CommCd.EvtStat.RUNNING));
        DrEvent event = events.stream()
                .filter(e -> CommCd.EvtStat.RUNNING.equals(e.getEventStatusCode()))
                .findFirst()
                .orElse(events.isEmpty() ? null : events.get(0));
        if (event == null) {
            return CampaignStatusDto.builder().state("NONE").build();
        }

        boolean running = CommCd.EvtStat.RUNNING.equals(event.getEventStatusCode());
        LocalDateTime start = event.getEventStartDateTime();
        LocalDateTime end = event.getEventEndDateTime();
        Double baseline = event.getBaselineKw();
        Double target = event.getTargetReductionKw();
        List<DrEventParticipation> participations = drEventParticipationRepository.findAllWithUserByEventId(event.getEventId());

        CampaignStatusDto.CampaignStatusDtoBuilder builder = CampaignStatusDto.builder()
                .state(event.getEventStatusCode())
                .eventId(event.getEventId())
                .startDateTime(start)
                .endDateTime(end)
                .joinOpenDateTime(event.getNotifyDateTime())
                .joinCloseDateTime(event.getJoinCloseDateTime())
                .joinable(event.isJoinableAt(now))
                .targetReductionKw(target)
                .baselineKw(baseline)
                .targetDemandKw(baseline == null || target == null ? null : SettlementCalculator.round2(baseline - target))
                .participantCount(participations.size());

        if (running) {
            long total = Math.max(1, Duration.between(start, end).toSeconds());
            long elapsed = Math.min(total, Math.max(0, Duration.between(start, now).toSeconds()));
            builder.minutesToEnd(Math.max(0, (long) Math.ceil(Duration.between(now, end).toSeconds() / 60.0)))
                    .progressPercent((int) (elapsed * 100 / total));

            // 감축현황: 지금 = 기준값 − 가장 최근 1분 값, 지금까지 = 기준값 − 시작부터의 5분 값 평균 (정산과 같은 계산)
            UUID eventSiteUuid = event.getSite().getSiteUuid();
            LocalDateTime until = now.isAfter(end) ? end : now;
            Double latest = demandService.latest1minKw(eventSiteUuid, start, until);
            SettlementCalculator.Result result = SettlementCalculator.calculate(
                    baseline, demandService.average5minKw(eventSiteUuid, start, until), target);
            builder.currentReductionKw(baseline == null || latest == null ? null
                            : Math.max(0, SettlementCalculator.round2(baseline - latest)))
                    .reductionKw(result.reductionKw())
                    .goalReached(result.goalAchieved());
        } else {
            builder.minutesToStart(Math.max(0, (long) Math.ceil(Duration.between(now, start).toSeconds() / 60.0)))
                    .progressPercent(0);
        }

        List<DrGuide> guides = drGuideRepository.findAllByUseFlagTrueOrderBySortIndexAsc();
        builder.guideCount(guides.size());

        if (member != null) {
            UUID sectionUuid = member.getSection() == null ? null : member.getSection().getSectionUuid();
            DrEventParticipation household = participations.stream()
                    .filter(p -> p.getSection().getSectionUuid().equals(sectionUuid))
                    .findFirst().orElse(null);
            boolean byMe = household != null && household.getUser().getUserUuid().equals(member.getUserUuid());
            Set<Long> checked = household == null ? Set.of()
                    : drEventParticipationGuideRepository.findAllByParticipationId(household.getParticipationId()).stream()
                    .map(DrEventParticipationGuide::getGuideId).collect(Collectors.toSet());
            builder.participated(household != null)
                    .participatedByMe(byMe)
                    .participantName(household == null ? null : household.getUser().getUserName())
                    .participatedAt(household == null ? null : household.getParticipationDateTime())
                    .expectedCredit(household != null ? household.getEstimatedCredit()
                            : member.getSection() == null ? null : settlementService.estimateParticipationCredit(event, member.getSection()))
                    .guides(guides.stream()
                            .map(g -> new CampaignStatusDto.GuideDto(g.getGuideId(), g.getGuideName(), g.getGuideDesc(),
                                    checked.contains(g.getGuideId())))
                            .toList())
                    .checkedCount(checked.size());
        } else {
            Map<Long, Integer> checkedCounts = new HashMap<>();
            if (!participations.isEmpty()) {
                List<Long> ids = participations.stream().map(DrEventParticipation::getParticipationId).toList();
                for (Object[] row : drEventParticipationGuideRepository.countByParticipationIds(ids)) {
                    checkedCounts.put((Long) row[0], ((Number) row[1]).intValue());
                }
            }
            builder.participants(participations.stream()
                    .map(p -> new CampaignStatusDto.ParticipantDto(
                            p.getUser().getUserName(),
                            p.getSection().getDong(),
                            p.getSection().getHo(),
                            p.getParticipationDateTime(),
                            checkedCounts.getOrDefault(p.getParticipationId(), 0)))
                    .toList());
        }
        return builder.build();
    }
}
