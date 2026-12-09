package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.domain.SiteDrConfig;
import com.companywe.communitydr.api.dto.AdminEventDto;
import com.companywe.communitydr.api.dto.EventResponseDto;
import com.companywe.communitydr.api.dto.PagingResponseDto;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.EventException;
import com.companywe.communitydr.api.repository.AlarmHistoryRepository;
import com.companywe.communitydr.api.repository.DrEventParticipationRepository;
import com.companywe.communitydr.api.repository.DrEventRepository;
import com.companywe.communitydr.api.repository.DrGuideRepository;
import com.companywe.communitydr.api.repository.SectionRepository;
import com.companywe.communitydr.api.repository.SiteDrConfigRepository;
import com.companywe.communitydr.api.repository.UsersRepository;
import com.companywe.communitydr.api.repository.query.AdminEventQueryRepository;
import com.companywe.xergy.commons.Pagination;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/** 운영자 이벤트 관리 화면의 조회 (REQ-15-01): 예정·진행 이벤트, 이벤트 이력, 이벤트별 참여자 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminEventQueryService {
    private static final List<String> ACTIVE = List.of(CommCd.EvtStat.PLANNED, CommCd.EvtStat.RUNNING);
    private static final List<String> HISTORY = List.of(CommCd.EvtStat.ENDED, CommCd.EvtStat.CANCELED);

    private final OperatorSiteService operatorSiteService;
    private final DrEventRepository drEventRepository;
    private final DrEventParticipationRepository drEventParticipationRepository;
    private final DrGuideRepository drGuideRepository;
    private final SectionRepository sectionRepository;
    private final UsersRepository usersRepository;
    private final AdminEventQueryRepository adminEventQueryRepository;
    private final CommonCodeService commonCodeService;
    private final SettlementService settlementService;
    private final SiteDrConfigRepository siteDrConfigRepository;
    private final AlarmHistoryRepository alarmHistoryRepository;

    public AdminEventDto.ListDto getEvents(Pagination pagination) {
        UUID siteUuid = operatorSiteService.getSite().getSiteUuid();
        Map<String, String> statusNames = commonCodeService.names(CommCd.Typ.EVENT_STATUS);

        List<EventResponseDto> active = drEventRepository
                .findAllBySite_SiteUuidAndEventStatusCodeInOrderByEventStartDateTimeAsc(siteUuid, ACTIVE).stream()
                .map(event -> withUrgeSent(event, toDto(event, statusNames)))
                .toList();

        Page<DrEvent> history = drEventRepository.findHistory(siteUuid, HISTORY,
                PageRequest.of(pagination.getOffset() / pagination.getLimit(), pagination.getLimit()));
        List<EventResponseDto> rows = history.getContent().stream()
                .map(event -> toDto(event, statusNames))
                .toList();
        return new AdminEventDto.ListDto(active, new PagingResponseDto<>(rows, (int) history.getTotalElements()));
    }

    /** 수동 발령 창: 다음 차수, 고를 수 있는 건물, 알림 대상 수 */
    public AdminEventDto.OptionsDto getOptions() {
        List<Site> sites = operatorSiteService.getSites();
        if (sites.isEmpty()) throw new EventException(ErrorCode.NOT_FOUND_SITE);
        int alarmTargetCount = (int) usersRepository.findMembersBySite(sites.get(0).getSiteUuid()).stream()
                .filter(user -> Boolean.TRUE.equals(user.getNotiUseFlag()))
                .count();
        return new AdminEventDto.OptionsDto(
                adminEventQueryRepository.nextEventNo(),
                sites.stream().map(site -> new AdminEventDto.SiteDto(site.getSiteUuid().toString(), site.getSiteName())).toList(),
                alarmTargetCount,
                siteDrConfigRepository.findById(sites.get(0).getSiteUuid()).map(SiteDrConfig::getCreditPerKw).orElse(null));
    }

    public AdminEventDto.ParticipantsDto getParticipants(Long eventId, Pagination pagination) {
        UUID siteUuid = operatorSiteService.getSite().getSiteUuid();
        DrEvent event = drEventRepository.findById(eventId)
                .filter(e -> e.getSite().getSiteUuid().equals(siteUuid))
                .orElseThrow(() -> new EventException(ErrorCode.NOT_FOUND_EVENT));
        int participantCount = (int) drEventParticipationRepository.countByEvent_EventId(eventId);
        long endedEventCount = drEventRepository.countBySite_SiteUuidAndEventStatusCode(siteUuid, CommCd.EvtStat.ENDED);

        return AdminEventDto.ParticipantsDto.builder()
                .event(withEstimate(event, EventResponseDto.of(event, participantCount,
                        commonCodeService.names(CommCd.Typ.EVENT_STATUS))))
                .householdCount((int) sectionRepository.countHouseholds(siteUuid))
                .guideCount(drGuideRepository.findAllByUseFlagTrueOrderBySortIndexAsc().size())
                .result(adminEventQueryRepository.findParticipants(siteUuid, eventId, endedEventCount,
                        pagination.getOffset(), pagination.getLimit()))
                .total(participantCount)
                .build();
    }

    // 참여 세대 수는 지금 센 값 (정산 뒤에는 정산할 때 기록한 값을 쓴다)
    private EventResponseDto toDto(DrEvent event, Map<String, String> statusNames) {
        return withEstimate(event, EventResponseDto.of(event,
                (int) drEventParticipationRepository.countByEvent_EventId(event.getEventId()), statusNames));
    }

    private EventResponseDto withUrgeSent(DrEvent event, EventResponseDto dto) {
        if (!CommCd.EvtStat.RUNNING.equals(event.getEventStatusCode())) return dto;
        return dto.withUrgeSent(alarmHistoryRepository.existsByEvent_EventIdAndAlarmTypeCode(event.getEventId(), CommCd.AlarmTyp.URGE));
    }

    /** 끝났지만 정산 전인 이벤트는 지금 계측값으로 계산한 예상 값을 보여 준다. 계측값이 모자라면 그대로 둔다 */
    private EventResponseDto withEstimate(DrEvent event, EventResponseDto dto) {
        if (!CommCd.EvtStat.ENDED.equals(event.getEventStatusCode())
                || !CommCd.SettleStat.WAITING.equals(event.getSettleStatusCode())) {
            return dto;
        }
        SettlementCalculator.Result result = settlementService.previewReduction(event);
        if (!result.measured()) return dto;
        return dto.withEstimate(result.baselineKw(), result.actualKw(), result.reductionKw(), result.goalAchieved());
    }
}
