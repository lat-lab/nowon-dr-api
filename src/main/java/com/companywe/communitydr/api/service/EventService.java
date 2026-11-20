package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.dto.EventCancelRequestDto;
import com.companywe.communitydr.api.dto.EventDispatchRequestDto;
import com.companywe.communitydr.api.dto.EventResponseDto;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.EventException;
import com.companywe.communitydr.api.repository.DrEventParticipationRepository;
import com.companywe.communitydr.api.repository.DrEventRepository;
import com.companywe.communitydr.api.repository.UsersSiteGroupRepository;
import com.companywe.communitydr.api.util.AuthenticationUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 운영자의 이벤트 관리: 수동 발령, 발령 취소 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EventService {
    private final DrEventRepository drEventRepository;
    private final DrEventParticipationRepository drEventParticipationRepository;
    private final UsersSiteGroupRepository usersSiteGroupRepository;
    private final CblService cblService;
    private final AlarmService alarmService;
    private final JdbcTemplate jdbcTemplate;
    private final CommonCodeService commonCodeService;

    /**
     * 수동 발령.
     * 1) 입력 확인 (15분 단위, 같은 날, 평일, 지금 이후, 다른 캠페인과 겹치지 않음)
     * 2) 기준부하를 만들 유사일을 고른다. 참고할 날이 하루도 없으면 발령하지 않는다
     * 3) "예정" 상태로 만들고(이벤트 차수는 evt_id 가 자동으로 붙는다) 기준부하를 저장한다
     * 4) 가입 세대에 예정 알람을 보내고 이력을 남긴다
     */
    @Transactional
    public EventResponseDto dispatch(EventDispatchRequestDto request) {
        LocalDateTime start = request.getStartDateTime();
        LocalDateTime end = request.getEndDateTime();
        if (start == null || end == null || request.getTargetReductionKw() == null || request.getUnitPrice() == null
                || request.getTargetReductionKw() <= 0 || request.getUnitPrice() <= 0) {
            throw new EventException(ErrorCode.INVALID_PARAMETER);
        }
        validateTime(start, end, LocalDateTime.now());
        if (!cblService.isDispatchableDay(start.toLocalDate())) {
            throw new EventException(ErrorCode.EVENT_NOT_WEEKDAY);
        }

        Site site = resolveSite(request.getSiteUuid());
        if (drEventRepository.existsOverlapped(site.getSiteUuid(), start, end)) {
            throw new EventException(ErrorCode.EVENT_OVERLAPPED);
        }

        // 이벤트를 저장하기 전에 기준부하를 만들 수 있는지 먼저 확인한다.
        // (저장한 뒤에 실패하면 이벤트 번호가 하나 건너뛰어 차수가 비게 된다)
        List<LocalDate> similarDays = cblService.findSimilarDays(site.getSiteUuid(), start, end);

        DrEvent event = drEventRepository.save(DrEvent.builder()
                .site(site)
                .eventStartDateTime(start)
                .eventEndDateTime(end)
                .targetReductionKw(request.getTargetReductionKw())
                .unitPrice(request.getUnitPrice())
                .eventStatusCode(CommCd.EvtStat.PLANNED)
                .build());

        event.updateCblKw(cblService.store(event, similarDays));
        alarmService.send(event, CommCd.AlarmTyp.PLANNED);
        log.info("[event] {}차 발령: {} ~ {}, 목표 {} kW, 단가 {}원", event.getEventId(), start, end,
                request.getTargetReductionKw(), request.getUnitPrice());
        return EventResponseDto.of(event, 0, commonCodeService.names("EVT_STAT"));
    }

    /** 15분 단위, 같은 날, 최소 15분, 지금 이후 */
    static void validateTime(LocalDateTime start, LocalDateTime end, LocalDateTime now) {
        boolean onQuarter = start.getMinute() % 15 == 0 && end.getMinute() % 15 == 0
                && start.getSecond() == 0 && end.getSecond() == 0 && start.getNano() == 0 && end.getNano() == 0;
        boolean sameDay = start.toLocalDate().equals(end.toLocalDate());
        boolean longEnough = Duration.between(start, end).toMinutes() >= 15;
        if (!onQuarter || !sameDay || !longEnough || !start.isAfter(now)) {
            throw new EventException(ErrorCode.INVALID_EVENT_TIME);
        }
    }

    /** 발령 취소: 시작 전(예정)까지만 가능. 취소 사유를 기록하고 취소 알람을 보낸다 */
    @Transactional
    public EventResponseDto cancel(Long eventId, EventCancelRequestDto request) {
        DrEvent event = getMyEvent(eventId);
        if (!CommCd.EvtStat.PLANNED.equals(event.getEventStatusCode())) {
            throw new EventException(ErrorCode.EVENT_NOT_CANCELABLE);
        }
        String reason = request == null || request.getCancelReason() == null ? null : request.getCancelReason().trim();
        if (reason != null && reason.length() > 200) reason = reason.substring(0, 200);

        // 다른 실행(시작 시각 도달)과 겹쳐도 한쪽만 성공한다
        if (drEventRepository.changeStatus(eventId, CommCd.EvtStat.PLANNED, CommCd.EvtStat.CANCELED) != 1) {
            throw new EventException(ErrorCode.EVENT_NOT_CANCELABLE);
        }
        event = drEventRepository.findById(eventId).orElseThrow(() -> new EventException(ErrorCode.NOT_FOUND_EVENT));
        event.cancel(reason);
        jdbcTemplate.update("DELETE FROM smd_cbl WHERE evt_id = ?", eventId);
        alarmService.send(event, CommCd.AlarmTyp.CANCEL);
        log.info("[event] {}차 발령 취소: {}", eventId, reason);
        return EventResponseDto.of(event, (int) drEventParticipationRepository.countByEvent_EventId(eventId),
                commonCodeService.names("EVT_STAT"));
    }

    public EventResponseDto get(Long eventId) {
        DrEvent event = getMyEvent(eventId);
        return EventResponseDto.of(event, (int) drEventParticipationRepository.countByEvent_EventId(eventId),
                commonCodeService.names("EVT_STAT"));
    }

    private DrEvent getMyEvent(Long eventId) {
        DrEvent event = drEventRepository.findById(eventId)
                .orElseThrow(() -> new EventException(ErrorCode.NOT_FOUND_EVENT));
        boolean mine = mySites().stream().anyMatch(site -> site.getSiteUuid().equals(event.getSite().getSiteUuid()));
        if (!mine) throw new EventException(ErrorCode.NOT_FOUND_EVENT);
        return event;
    }

    /** 이벤트 건물: 운영자가 담당하는 건물 중에서만 고를 수 있다 */
    private Site resolveSite(String siteUuid) {
        List<Site> sites = mySites();
        if (sites.isEmpty()) throw new EventException(ErrorCode.NOT_FOUND_SITE);
        if (siteUuid == null || siteUuid.isBlank()) return sites.get(0);
        return sites.stream()
                .filter(site -> site.getSiteUuid().toString().equals(siteUuid))
                .findFirst()
                .orElseThrow(() -> new EventException(ErrorCode.NOT_FOUND_SITE));
    }

    private List<Site> mySites() {
        return usersSiteGroupRepository.findSitesByUserUuid(AuthenticationUtil.getUserUuid());
    }
}
