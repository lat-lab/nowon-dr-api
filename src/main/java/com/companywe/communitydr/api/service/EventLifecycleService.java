package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.CreditHistory;
import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.domain.DrEventParticipation;
import com.companywe.communitydr.api.repository.CreditHistoryRepository;
import com.companywe.communitydr.api.repository.DrEventParticipationRepository;
import com.companywe.communitydr.api.repository.DrEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 캠페인 상태 전환과 정산.
 *   예정 → 진행 : 시작 시각이 되면
 *   진행 → 종료 : 종료 시각이 되면
 *   정산        : 종료 뒤 마지막 계측값이 들어올 시간을 두고(기본 90초) 한 번만
 * 상태는 "지금 상태가 맞을 때만" 바꾸므로 같은 작업이 두 번 돌아도 한 번만 처리된다.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EventLifecycleService {
    private final DrEventRepository drEventRepository;
    private final DrEventParticipationRepository drEventParticipationRepository;
    private final CreditHistoryRepository creditHistoryRepository;
    private final AlarmService alarmService;
    private final JdbcTemplate jdbcTemplate;

    /** 종료 뒤 정산까지 기다리는 시간 (초). 마지막 1분의 계측값이 들어온 뒤 정산하기 위해서다 */
    @Value("${cdr.event.settle-delay-seconds:90}")
    private int settleDelaySeconds;

    /** 캠페인 구간의 계측값이 다 들어오기를 기다리는 최대 시간 (분). 지나면 있는 값으로 정산한다 */
    @Value("${cdr.event.settle-max-wait-minutes:1440}")
    private int settleMaxWaitMinutes;

    /** 첫 참여금, 연속 참여금 (원). 0 이면 적립하지 않는다 */
    @Value("${cdr.credit.first:1000}")
    private int firstCredit;

    @Value("${cdr.credit.streak:1000}")
    private int streakCredit;

    public List<DrEvent> findToStart(LocalDateTime now) {
        return drEventRepository.findAllByEventStatusCodeAndEventStartDateTimeLessThanEqual(CommCd.EvtStat.PLANNED, now);
    }

    public List<DrEvent> findToEnd(LocalDateTime now) {
        return drEventRepository.findAllByEventStatusCodeAndEventEndDateTimeLessThanEqual(CommCd.EvtStat.RUNNING, now);
    }

    public List<DrEvent> findToSettle(LocalDateTime now) {
        return drEventRepository.findAllByEventStatusCodeAndSettlementAmountIsNullAndEventEndDateTimeLessThanEqual(
                CommCd.EvtStat.ENDED, now.minusSeconds(settleDelaySeconds));
    }

    @Transactional
    public boolean start(Long eventId) {
        if (drEventRepository.changeStatus(eventId, CommCd.EvtStat.PLANNED, CommCd.EvtStat.RUNNING) != 1) return false;
        DrEvent event = drEventRepository.findById(eventId).orElseThrow();
        alarmService.send(event, CommCd.AlarmTyp.START);
        log.info("[event] {}차 시작", eventId);
        return true;
    }

    @Transactional
    public boolean end(Long eventId) {
        if (drEventRepository.changeStatus(eventId, CommCd.EvtStat.RUNNING, CommCd.EvtStat.ENDED) != 1) return false;
        DrEvent event = drEventRepository.findById(eventId).orElseThrow();
        alarmService.send(event, CommCd.AlarmTyp.END);
        log.info("[event] {}차 종료", eventId);
        return true;
    }

    /**
     * 정산: 감축량을 확정하고 참여자별 크레딧을 "정산 중"으로 만든다.
     *   감축량(kWh) = 캠페인 시간 동안의 (기준부하 − 실제 수요전력) 합계 (단지 전체 계량값 기준)
     *   정산 총액 = 감축량 × 단가, 1인당 = 총액 ÷ 참여자 수 (원 미만 버림)
     * @return 이번 실행이 정산했으면 true
     */
    @Transactional
    public boolean settle(Long eventId) {
        DrEvent event = drEventRepository.findById(eventId).orElseThrow();
        List<DrEventParticipation> participations = drEventParticipationRepository.findAllWithUserByEventId(eventId);

        Map<String, Object> measured = measure(event, event.getEventEndDateTime());

        // 계측값이 다 들어온 뒤에 정산한다. 정산은 한 번뿐이라, 서버가 꺼져 있었거나 계측 API 가 늦어
        // 값이 빠진 채로 계산하면 감축량이 적게 확정된다. 덜 들어왔으면 다음 실행으로 미룬다.
        long measuredMinutes = ((Number) measured.get("minutes")).longValue();
        long expectedMinutes = countCblMinutes(eventId);
        if (measuredMinutes < expectedMinutes) {
            long waitedMinutes = Duration.between(event.getEventEndDateTime(), LocalDateTime.now()).toMinutes();
            if (waitedMinutes < settleMaxWaitMinutes) {
                if (waitedMinutes % 10 == 2) {
                    log.warn("[event] {}차 정산 대기: 계측값 {}/{}분 (종료 후 {}분 경과)", eventId, measuredMinutes, expectedMinutes, waitedMinutes);
                }
                return false;
            }
            log.warn("[event] {}차 계측값이 {}/{}분만 들어온 채로 정산합니다 (종료 후 {}분 경과)", eventId, measuredMinutes, expectedMinutes, waitedMinutes);
        }
        double rawKwh = ((Number) measured.get("kwh")).doubleValue();
        Double cblKw = measured.get("cbl") == null ? event.getCblKw()
                : Double.valueOf(Math.round(((Number) measured.get("cbl")).doubleValue() * 10) / 10.0);

        SettlementCalculator.Result result = SettlementCalculator.calculate(rawKwh, event.getUnitPrice(), participations.size());
        double hours = event.durationHours();
        double reductionKw = hours > 0 ? Math.round(result.reductionKwh() / hours * 10) / 10.0 : 0;

        // 아직 정산하지 않은 종료 캠페인일 때만 기록된다. 0 이면 다른 실행이 이미 정산한 것이다
        if (drEventRepository.recordSettlement(eventId, cblKw, reductionKw, result.reductionKwh(),
                result.settlementAmount(), participations.size(), result.perCredit()) != 1) {
            return false;
        }

        // 연속 참여 판정용: 이 캠페인 바로 앞에 끝난 캠페인
        DrEvent previous = drEventRepository
                .findFirstBySite_SiteUuidAndEventStatusCodeAndEventStartDateTimeLessThanOrderByEventStartDateTimeDesc(
                        event.getSite().getSiteUuid(), CommCd.EvtStat.ENDED, event.getEventStartDateTime())
                .orElse(null);

        for (DrEventParticipation participation : participations) {
            participation.updateEstimatedCredit(result.perCredit());

            if (result.perCredit() > 0) {
                saveCredit(participation, event, CommCd.CrdtTyp.SAVING, result.perCredit());
            }
            // 고정 적립금은 감축량과 별개로 적립한다
            boolean first = !drEventParticipationRepository.existsEarlierParticipation(
                    participation.getUser().getUserUuid(), event.getEventStartDateTime());
            if (first && firstCredit > 0) {
                saveCredit(participation, event, CommCd.CrdtTyp.FIRST, firstCredit);
            }
            boolean streak = previous != null && drEventParticipationRepository.existsByEvent_EventIdAndUser_UserUuid(
                    previous.getEventId(), participation.getUser().getUserUuid());
            if (streak && streakCredit > 0) {
                saveCredit(participation, event, CommCd.CrdtTyp.STREAK, streakCredit);
            }
        }

        log.info("[event] {}차 정산: 감축량 {} kWh × {}원 = {}원, 참여 {}세대, 세대당 {}원", eventId,
                result.reductionKwh(), event.getUnitPrice(), result.settlementAmount(), participations.size(), result.perCredit());
        return true;
    }

    /** 기준부하가 있는 분 수 = 정산에 필요한 계측값의 분 수 */
    private long countCblMinutes(Long eventId) {
        Long count = jdbcTemplate.queryForObject(
                "SELECT count(DISTINCT \"timestamp\") FROM smd_cbl WHERE evt_id = ?", Long.class, eventId);
        return count == null ? 0 : count;
    }

    private void saveCredit(DrEventParticipation participation, DrEvent event, String typeCode, int amount) {
        creditHistoryRepository.save(CreditHistory.builder()
                .user(participation.getUser())
                .event(event)
                .creditTypeCode(typeCode)
                .creditAmount(amount)
                .creditStatusCode(CommCd.CrdtStat.SETTLING)
                .creditDate(event.getEventEndDateTime().toLocalDate())
                .build());
    }

    /**
     * 시작부터 until 까지의 감축량을 계량값으로 구한다.
     * @return kwh: (기준부하 − 실제) 합계 ÷ 60, cbl: 기준부하 평균, minutes: 계산에 쓴 분 수
     */
    public Map<String, Object> measure(DrEvent event, LocalDateTime until) {
        return jdbcTemplate.queryForMap(
                "SELECT coalesce(sum(c.v - a.v), 0) / 60.0 AS kwh, avg(c.v) AS cbl, count(*) AS minutes " +
                        "  FROM (SELECT \"timestamp\" AS ts, sum(value) AS v FROM smd_cbl WHERE evt_id = ? GROUP BY 1) c " +
                        "  JOIN (SELECT \"timestamp\" AS ts, sum(value) AS v FROM smd_data_1 " +
                        "         WHERE site_uuid = ? AND \"timestamp\" >= ? AND \"timestamp\" < ? GROUP BY 1) a USING (ts) " +
                        " WHERE c.ts >= ? AND c.ts < ?",
                event.getEventId(), event.getSite().getSiteUuid().toString(),
                Timestamp.valueOf(event.getEventStartDateTime()), Timestamp.valueOf(until),
                Timestamp.valueOf(event.getEventStartDateTime()), Timestamp.valueOf(until));
    }
}
