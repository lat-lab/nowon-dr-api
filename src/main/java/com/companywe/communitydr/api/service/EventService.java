package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.domain.SiteDrConfig;
import com.companywe.communitydr.api.dto.EventCancelRequestDto;
import com.companywe.communitydr.api.dto.EventDispatchRequestDto;
import com.companywe.communitydr.api.dto.EventResponseDto;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.EventException;
import com.companywe.communitydr.api.repository.AlarmHistoryRepository;
import com.companywe.communitydr.api.repository.DrEventParticipationRepository;
import com.companywe.communitydr.api.repository.DrEventRepository;
import com.companywe.communitydr.api.repository.HolidayRepository;
import com.companywe.communitydr.api.repository.SiteDrConfigRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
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
    private final AlarmHistoryRepository alarmHistoryRepository;
    private final HolidayRepository holidayRepository;
    private final SiteDrConfigRepository siteDrConfigRepository;
    private final OperatorSiteService operatorSiteService;
    private final AlarmService alarmService;
    private final EventLifecycleService eventLifecycleService;
    private final SettlementService settlementService;
    private final CommonCodeService commonCodeService;

    /** 수동 발령: "예정" 상태로 만든다. 예정 알림 시각(시작 1시간 전)이 이미 지났으면 여기서 바로 보낸다 */
    @Transactional
    public EventResponseDto dispatch(EventDispatchRequestDto request) {
        LocalDateTime start = request.getStartDateTime();
        LocalDateTime end = request.getEndDateTime();
        if (start == null || end == null || request.getTargetReductionKw() == null || request.getTargetReductionKw() <= 0
                || (request.getCreditPerKw() != null && request.getCreditPerKw() < 0)) {
            throw new EventException(ErrorCode.INVALID_PARAMETER);
        }
        validateTime(start, end, LocalDateTime.now());
        if (!isDispatchableDay(start.toLocalDate())) {
            throw new EventException(ErrorCode.EVENT_NOT_WEEKDAY);
        }

        Site site = resolveSite(request.getSiteUuid());
        // 겹침 확인부터 저장까지 건물 설정 줄을 잠근다. 동시에 들어온 발령은 앞의 것이 끝난 뒤 겹침 확인을 한다
        SiteDrConfig config = siteDrConfigRepository.findByIdForUpdate(site.getSiteUuid()).orElse(null);
        if (drEventRepository.existsOverlapped(site.getSiteUuid(), start, end)) {
            throw new EventException(ErrorCode.EVENT_OVERLAPPED);
        }

        DrEvent event = drEventRepository.save(DrEvent.builder()
                .site(site)
                .eventStartDateTime(start)
                .eventEndDateTime(end)
                .targetReductionKw(request.getTargetReductionKw())
                .creditPerKw(request.getCreditPerKw() != null ? request.getCreditPerKw()
                        : config == null ? null : config.getCreditPerKw())
                .eventStatusCode(CommCd.EvtStat.PLANNED)
                .build());
        if (!event.getNotifyDateTime().isAfter(LocalDateTime.now())) {
            eventLifecycleService.notifyPlanned(event.getEventId());
        }

        log.info("[event] {}차 발령: {} ~ {}, 목표 {} kW, kW 당 {}원, 예정 알림 {}", event.getEventId(), start, end,
                request.getTargetReductionKw(), event.getCreditPerKw(), event.getNotifyDateTime());
        return EventResponseDto.of(event, 0, commonCodeService.names(CommCd.Typ.EVENT_STATUS));
    }

    static void validateTime(LocalDateTime start, LocalDateTime end, LocalDateTime now) {
        boolean onQuarter = start.getMinute() % 15 == 0 && end.getMinute() % 15 == 0
                && start.getSecond() == 0 && end.getSecond() == 0 && start.getNano() == 0 && end.getNano() == 0;
        boolean sameDay = start.toLocalDate().equals(end.toLocalDate());
        boolean longEnough = Duration.between(start, end).toMinutes() >= 15;
        if (!onQuarter || !sameDay || !longEnough || !start.isAfter(now)) {
            throw new EventException(ErrorCode.INVALID_EVENT_TIME);
        }
    }

    private boolean isDispatchableDay(LocalDate date) {
        DayOfWeek day = date.getDayOfWeek();
        boolean weekday = day != DayOfWeek.SATURDAY && day != DayOfWeek.SUNDAY;
        return weekday && holidayRepository.findAllByDateBetween(date, date).isEmpty();
    }

    /** 발령 취소: 시작 전(예정)까지만 가능. 취소 알림은 예정 알림이 이미 나간 캠페인에만 보내고, 참여할 때 준 크레딧은 거둔다 */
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
        int revoked = settlementService.revokeParticipationCredits(eventId);
        if (alarmHistoryRepository.existsByEvent_EventIdAndAlarmTypeCode(eventId, CommCd.AlarmTyp.PLANNED)) {
            alarmService.send(event, CommCd.AlarmTyp.CANCEL);
        }
        log.info("[event] {}차 발령 취소: {} (거둔 참여 크레딧 {}건)", eventId, reason, revoked);
        return EventResponseDto.of(event, (int) drEventParticipationRepository.countByEvent_EventId(eventId),
                commonCodeService.names(CommCd.Typ.EVENT_STATUS));
    }

    /** 감축 독려 알림을 지금 보낸다 (운영자가 필요할 때만) */
    @Transactional
    public EventResponseDto urge(Long eventId) {
        DrEvent event = getMyEvent(eventId);
        eventLifecycleService.urge(eventId, LocalDateTime.now());
        return EventResponseDto.of(event, (int) drEventParticipationRepository.countByEvent_EventId(eventId),
                commonCodeService.names(CommCd.Typ.EVENT_STATUS)).withUrgeSent(true);
    }

    public EventResponseDto get(Long eventId) {
        DrEvent event = getMyEvent(eventId);
        return EventResponseDto.of(event, (int) drEventParticipationRepository.countByEvent_EventId(eventId),
                commonCodeService.names(CommCd.Typ.EVENT_STATUS));
    }

    private DrEvent getMyEvent(Long eventId) {
        DrEvent event = drEventRepository.findById(eventId)
                .orElseThrow(() -> new EventException(ErrorCode.NOT_FOUND_EVENT));
        boolean mine = operatorSiteService.getSites().stream()
                .anyMatch(site -> site.getSiteUuid().equals(event.getSite().getSiteUuid()));
        if (!mine) throw new EventException(ErrorCode.NOT_FOUND_EVENT);
        return event;
    }

    private Site resolveSite(String siteUuid) {
        List<Site> sites = operatorSiteService.getSites();
        if (sites.isEmpty()) throw new EventException(ErrorCode.NOT_FOUND_SITE);
        if (siteUuid == null || siteUuid.isBlank()) return sites.get(0);
        return sites.stream()
                .filter(site -> site.getSiteUuid().toString().equals(siteUuid))
                .findFirst()
                .orElseThrow(() -> new EventException(ErrorCode.NOT_FOUND_SITE));
    }
}
