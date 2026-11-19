package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.domain.DrEventParticipation;
import com.companywe.communitydr.api.domain.DrEventParticipationGuide;
import com.companywe.communitydr.api.domain.DrGuide;
import com.companywe.communitydr.api.dto.CampaignStatusDto;
import com.companywe.communitydr.api.repository.DrEventParticipationGuideRepository;
import com.companywe.communitydr.api.repository.DrEventParticipationRepository;
import com.companywe.communitydr.api.repository.DrEventRepository;
import com.companywe.communitydr.api.repository.DrGuideRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 메인 화면의 절전 캠페인 상태 (없음 / 예정 / 진행중).
 * 진행 중인 캠페인이 있으면 그것을, 없으면 가장 가까운 예정 캠페인을 보여 준다.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CampaignStatusService {
    private final DrEventRepository drEventRepository;
    private final DrEventParticipationRepository drEventParticipationRepository;
    private final DrEventParticipationGuideRepository drEventParticipationGuideRepository;
    private final DrGuideRepository drGuideRepository;
    private final EventLifecycleService eventLifecycleService;
    private final JdbcTemplate jdbcTemplate;

    /**
     * @param memberUuid 참여자면 본인 uuid (참여 여부와 실천 체크를 채운다). 운영자면 null (참여 세대 리스트를 채운다)
     */
    public CampaignStatusDto getStatus(UUID siteUuid, UUID memberUuid, LocalDateTime now) {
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
        Double cbl = event.getCblKw();
        Double target = event.getTargetReductionKw();
        List<DrEventParticipation> participations = drEventParticipationRepository.findAllWithUserByEventId(event.getEventId());

        CampaignStatusDto.CampaignStatusDtoBuilder builder = CampaignStatusDto.builder()
                .state(event.getEventStatusCode())
                .eventId(event.getEventId())
                .startDateTime(start)
                .endDateTime(end)
                .targetReductionKw(target)
                .unitPrice(event.getUnitPrice())
                .expectedSettlementAmount(target == null ? null
                        : SettlementCalculator.expectedAmount(target, event.durationHours(), event.getUnitPrice()))
                .cblKw(cbl)
                .targetDemandKw(cbl == null || target == null ? null : round1(cbl - target))
                .participantCount(participations.size());

        if (running) {
            long total = Math.max(1, Duration.between(start, end).toSeconds());
            long elapsed = Math.min(total, Math.max(0, Duration.between(start, now).toSeconds()));
            builder.minutesToEnd(Math.max(0, (long) Math.ceil(Duration.between(now, end).toSeconds() / 60.0)))
                    .progressPercent((int) (elapsed * 100 / total));

            // 감축현황: 지금 감축 중인 전력 = 가장 최근 1분의 (기준부하 − 실제), 감축량 = 시작부터 지금까지 합계
            Map<String, Object> measured = eventLifecycleService.measure(event, now.isAfter(end) ? end : now);
            SettlementCalculator.Result result = SettlementCalculator.calculate(
                    ((Number) measured.get("kwh")).doubleValue(), event.getUnitPrice(), participations.size());
            builder.currentReductionKw(currentReductionKw(event, now))
                    .reductionKwh(result.reductionKwh())
                    .estimatedSettlementAmount(result.settlementAmount())
                    .perHouseholdAmount(result.perCredit());
        } else {
            builder.minutesToStart(Math.max(0, (long) Math.ceil(Duration.between(now, start).toSeconds() / 60.0)))
                    .progressPercent(0);
        }

        List<DrGuide> guides = drGuideRepository.findAllByUseFlagTrueOrderBySortIndexAsc();
        builder.guideCount(guides.size());

        if (memberUuid != null) {
            DrEventParticipation mine = participations.stream()
                    .filter(p -> p.getUser().getUserUuid().equals(memberUuid))
                    .findFirst().orElse(null);
            Set<Long> checked = mine == null ? Set.of()
                    : drEventParticipationGuideRepository.findAllByParticipationId(mine.getParticipationId()).stream()
                    .map(DrEventParticipationGuide::getGuideId).collect(Collectors.toSet());
            builder.participated(mine != null)
                    .participatedAt(mine == null ? null : mine.getParticipationDateTime())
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
                            p.getHousehold() == null ? p.getUser().getUserName() : p.getHousehold().getHouseholdName(),
                            p.getHousehold() == null ? null : p.getHousehold().getDong(),
                            p.getHousehold() == null ? null : p.getHousehold().getHo(),
                            p.getParticipationDateTime(),
                            checkedCounts.getOrDefault(p.getParticipationId(), 0)))
                    .toList());
        }
        return builder.build();
    }

    /** 가장 최근에 잰 1분의 (기준부하 − 실제 수요전력). 값이 없으면 null */
    private Double currentReductionKw(DrEvent event, LocalDateTime now) {
        List<Double> rows = jdbcTemplate.query(
                "SELECT c.v - a.v AS kw " +
                        "  FROM (SELECT \"timestamp\" AS ts, sum(value) AS v FROM smd_cbl WHERE evt_id = ? GROUP BY 1) c " +
                        "  JOIN (SELECT \"timestamp\" AS ts, sum(value) AS v FROM smd_data_1 " +
                        "         WHERE site_uuid = ? AND \"timestamp\" >= ? AND \"timestamp\" <= ? GROUP BY 1) a USING (ts) " +
                        " ORDER BY c.ts DESC LIMIT 1",
                (rs, i) -> rs.getDouble("kw"),
                event.getEventId(), event.getSite().getSiteUuid().toString(),
                Timestamp.valueOf(event.getEventStartDateTime()), Timestamp.valueOf(now));
        return rows.isEmpty() ? null : round1(rows.get(0));
    }

    private static double round1(double value) {
        return Math.round(value * 10) / 10.0;
    }
}
