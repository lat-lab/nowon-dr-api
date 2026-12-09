package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.EventException;
import com.companywe.communitydr.api.repository.AlarmHistoryRepository;
import com.companywe.communitydr.api.repository.DrEventParticipationRepository;
import com.companywe.communitydr.api.repository.DrEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** 캠페인 상태 전환과 알림. 상태는 "지금 상태가 맞을 때만" 바꾸므로 같은 작업이 두 번 돌아도 한 번만 처리된다 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EventLifecycleService {
    /** 기준값을 만드는 5분 값의 개수 (시작 직전 1시간) */
    private static final int BASELINE_SLOTS = 12;
    /** 시작하고 이만큼 지나면 5분 값이 덜 모였어도 있는 값으로 기준값을 채운다 */
    private static final int BASELINE_WAIT_MINUTES = 5;

    /** 종료하고 이만큼 지나면 계측값이 덜 들어왔어도 종료 알림을 보낸다 */
    private static final int END_WAIT_MINUTES = 10;
    /** 끝난 지 이보다 오래된 캠페인의 종료 알림은 보내지 않는다 */
    private static final int END_NOTIFY_HOURS = 6;

    private final DrEventRepository drEventRepository;
    private final DrEventParticipationRepository drEventParticipationRepository;
    private final AlarmHistoryRepository alarmHistoryRepository;
    private final AlarmService alarmService;
    private final DemandService demandService;

    /** 정산과 같은 기준: 1분 값이 이 비율보다 적게 들어온 구간은 값이 없는 것으로 본다 */
    @Value("${cdr.settle-min-coverage:0.8}")
    private double minCoverage = 0.8;

    public List<DrEvent> findToNotify(LocalDateTime now) {
        return drEventRepository.findToNotify(now);
    }

    public List<DrEvent> findToStart(LocalDateTime now) {
        return drEventRepository.findAllByEventStatusCodeAndEventStartDateTimeLessThanEqual(CommCd.EvtStat.PLANNED, now);
    }

    public List<DrEvent> findToEnd(LocalDateTime now) {
        return drEventRepository.findAllByEventStatusCodeAndEventEndDateTimeLessThanEqual(CommCd.EvtStat.RUNNING, now);
    }

    public List<DrEvent> findToNotifyEnd(LocalDateTime now) {
        return drEventRepository.findToNotifyEnd(now.minusHours(END_NOTIFY_HOURS));
    }

    public List<DrEvent> findToFillBaseline() {
        return drEventRepository.findAllByEventStatusCodeAndBaselineKwIsNull(CommCd.EvtStat.RUNNING);
    }

    /** 캠페인 줄을 잠근 뒤 발송 기록을 다시 확인하므로 두 번 나가지 않는다 */
    @Transactional
    public boolean notifyPlanned(Long eventId) {
        DrEvent event = drEventRepository.findByIdForUpdate(eventId).orElseThrow();
        if (!CommCd.EvtStat.PLANNED.equals(event.getEventStatusCode())
                || alarmHistoryRepository.existsByEvent_EventIdAndAlarmTypeCode(eventId, CommCd.AlarmTyp.PLANNED)) {
            return false;
        }
        alarmService.send(event, CommCd.AlarmTyp.PLANNED);
        log.info("[event] {}차 예정 알림", eventId);
        return true;
    }

    /** 예정 → 진행. 서버가 멈춰 있다가 켜져 종료 시각까지 지난 캠페인은 시작 알림 없이 상태만 넘긴다 */
    @Transactional
    public boolean start(Long eventId, LocalDateTime now) {
        if (drEventRepository.changeStatus(eventId, CommCd.EvtStat.PLANNED, CommCd.EvtStat.RUNNING) != 1) return false;
        DrEvent event = drEventRepository.findById(eventId).orElseThrow();
        if (now.isBefore(event.getEventEndDateTime())) {
            alarmService.send(event, CommCd.AlarmTyp.START);
            log.info("[event] {}차 시작", eventId);
        } else {
            log.info("[event] {}차 시작 (종료 시각이 지나 시작 알림은 보내지 않음)", eventId);
        }
        return true;
    }

    @Transactional
    public boolean end(Long eventId) {
        if (drEventRepository.changeStatus(eventId, CommCd.EvtStat.RUNNING, CommCd.EvtStat.ENDED) != 1) return false;
        log.info("[event] {}차 종료", eventId);
        return true;
    }

    @Transactional
    public void notifyJoined(Long eventId, UUID userUuid) {
        DrEvent event = drEventRepository.findById(eventId).orElseThrow();
        alarmService.send(event, CommCd.AlarmTyp.JOIN, List.of(userUuid), null);
    }

    /**
     * 감축 독려: 운영자가 직접 보낸다 (자동으로 보내지 않는다). 진행 중인 캠페인에 참여한 사람들에게 한 번만.
     * 문구가 "감축량이 저조합니다"라서 감축량을 모르거나 이미 목표를 채웠으면 보내지 않는다.
     */
    @Transactional
    public void urge(Long eventId, LocalDateTime now) {
        DrEvent event = drEventRepository.findByIdForUpdate(eventId).orElseThrow(() -> new EventException(ErrorCode.NOT_FOUND_EVENT));
        if (!CommCd.EvtStat.RUNNING.equals(event.getEventStatusCode()) || !now.isBefore(event.getEventEndDateTime())) {
            throw new EventException(ErrorCode.EVENT_NOT_RUNNING);
        }
        if (alarmHistoryRepository.existsByEvent_EventIdAndAlarmTypeCode(eventId, CommCd.AlarmTyp.URGE)) {
            throw new EventException(ErrorCode.EVENT_URGE_ALREADY_SENT);
        }
        List<UUID> participants = drEventParticipationRepository.findAllWithUserByEventId(eventId).stream()
                .map(participation -> participation.getUser().getUserUuid())
                .toList();
        if (participants.isEmpty()) throw new EventException(ErrorCode.EVENT_NO_PARTICIPANT);

        SettlementCalculator.Result result = SettlementCalculator.calculate(event.getBaselineKw(),
                demandService.average5minKw(event.getSite().getSiteUuid(), event.getEventStartDateTime(), now),
                event.getTargetReductionKw());
        if (!result.measured()) throw new EventException(ErrorCode.EVENT_NOT_MEASURED);
        if (Boolean.TRUE.equals(result.goalAchieved())) throw new EventException(ErrorCode.EVENT_GOAL_REACHED);

        alarmService.send(event, CommCd.AlarmTyp.URGE, participants, result);
        log.info("[event] {}차 감축 독려 알림 (감축량 {} kW, 목표 {} kW)", eventId, result.reductionKw(), event.getTargetReductionKw());
    }

    /** 종료 알림: 감축량이 정산과 달라지지 않게 마지막 계측값까지 들어온 뒤 보낸다. 기다려도 모자라면 정산과 같은 기준으로 보고, 그보다 적으면 "집계 중" */
    @Transactional
    public boolean notifyEnded(Long eventId, LocalDateTime now) {
        DrEvent event = drEventRepository.findByIdForUpdate(eventId).orElseThrow();
        if (!CommCd.EvtStat.ENDED.equals(event.getEventStatusCode())
                || alarmHistoryRepository.existsByEvent_EventIdAndAlarmTypeCode(eventId, CommCd.AlarmTyp.END)) {
            return false;
        }
        UUID siteUuid = event.getSite().getSiteUuid();
        LocalDateTime start = event.getEventStartDateTime();
        LocalDateTime end = event.getEventEndDateTime();
        boolean complete = demandService.count1minSamples(siteUuid, start, end) >= event.durationMinutes();
        if (!complete && now.isBefore(end.plusMinutes(END_WAIT_MINUTES))) return false;

        SettlementCalculator.Result result = SettlementCalculator.calculate(
                measuredAverageKw(siteUuid, start.minusHours(1), start), measuredAverageKw(siteUuid, start, end),
                event.getTargetReductionKw());
        alarmService.send(event, CommCd.AlarmTyp.END, null, result);
        log.info("[event] {}차 종료 알림", eventId);
        return true;
    }

    private Double measuredAverageKw(UUID siteUuid, LocalDateTime from, LocalDateTime to) {
        long minutes = Duration.between(from, to).toMinutes();
        // 곱셈 오차로 딱 맞는 개수가 모자라게 나오지 않게 여유를 둔다
        if (demandService.count1minSamples(siteUuid, from, to) + 1e-9 < minutes * minCoverage) return null;
        return demandService.average5minKw(siteUuid, from, to);
    }

    /** 진행 중인 캠페인의 기준값(시작 직전 1시간 평균)을 채운다. 최종 값은 정산할 때 다시 계산해 덮는다 */
    @Transactional
    public boolean fillBaseline(Long eventId, LocalDateTime now) {
        DrEvent event = drEventRepository.findById(eventId).orElseThrow();
        if (!CommCd.EvtStat.RUNNING.equals(event.getEventStatusCode()) || event.getBaselineKw() != null) return false;

        UUID siteUuid = event.getSite().getSiteUuid();
        LocalDateTime start = event.getEventStartDateTime();
        boolean complete = demandService.count5min(siteUuid, start.minusHours(1), start) >= BASELINE_SLOTS;
        if (!complete && now.isBefore(start.plusMinutes(BASELINE_WAIT_MINUTES))) return false;

        Double baselineKw = SettlementCalculator.round2(demandService.average5minKw(siteUuid, start.minusHours(1), start));
        if (baselineKw == null) return false;
        event.updateBaselineKw(baselineKw);
        log.info("[event] {}차 기준값 {} kW", eventId, baselineKw);
        return true;
    }
}
