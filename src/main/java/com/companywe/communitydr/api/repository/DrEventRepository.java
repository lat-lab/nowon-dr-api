package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.DrEvent;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DrEventRepository extends JpaRepository<DrEvent, Long> {

    List<DrEvent> findAllBySite_SiteUuidAndEventStatusCodeInOrderByEventStartDateTimeAsc(UUID siteUuid, Collection<String> statusCodes);

    @Query(value = "select e from DrEvent e join fetch e.site where e.site.siteUuid = :siteUuid and e.eventStatusCode in :statusCodes " +
            "order by e.eventStartDateTime desc, e.eventId desc",
            countQuery = "select count(e) from DrEvent e where e.site.siteUuid = :siteUuid and e.eventStatusCode in :statusCodes")
    Page<DrEvent> findHistory(@Param("siteUuid") UUID siteUuid, @Param("statusCodes") Collection<String> statusCodes, Pageable pageable);

    long countBySite_SiteUuidAndEventStatusCode(UUID siteUuid, String statusCode);

    @Query("select count(e) > 0 from DrEvent e where e.site.siteUuid = :siteUuid and e.eventStatusCode <> 'CANCELED' " +
            "and e.eventStartDateTime < :end and e.eventEndDateTime > :start")
    boolean existsOverlapped(@Param("siteUuid") UUID siteUuid, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /** 예정 알림을 보낼 캠페인. 시작 시각이 이미 지난 것은 뺀다 (곧바로 시작 알림이 나가므로) */
    @Query("select e from DrEvent e where e.eventStatusCode = 'PLANNED' and e.notifyDateTime <= :now and e.eventStartDateTime > :now " +
            "and not exists (select a.alarmId from AlarmHistory a where a.event = e and a.alarmTypeCode = 'PLANNED')")
    List<DrEvent> findToNotify(@Param("now") LocalDateTime now);

    /** 감축 독려를 볼 캠페인: 참여 마감 시각(캠페인 절반 시점)이 since ~ now 사이인 것 */
    @Query("select e from DrEvent e where e.eventStatusCode = 'RUNNING' and e.joinCloseDateTime <= :now and e.joinCloseDateTime > :since " +
            "and not exists (select a.alarmId from AlarmHistory a where a.event = e and a.alarmTypeCode = 'URGE')")
    List<DrEvent> findToUrge(@Param("since") LocalDateTime since, @Param("now") LocalDateTime now);

    @Query("select e from DrEvent e where e.eventStatusCode = 'ENDED' and e.eventEndDateTime > :since " +
            "and not exists (select a.alarmId from AlarmHistory a where a.event = e and a.alarmTypeCode = 'END')")
    List<DrEvent> findToNotifyEnd(@Param("since") LocalDateTime since);

    /** 같은 알림을 두 번 보내지 않으려고 줄을 잠그고 읽는다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from DrEvent e where e.eventId = :eventId")
    Optional<DrEvent> findByIdForUpdate(@Param("eventId") Long eventId);

    List<DrEvent> findAllByEventStatusCodeAndEventStartDateTimeLessThanEqual(String statusCode, LocalDateTime now);

    List<DrEvent> findAllByEventStatusCodeAndEventEndDateTimeLessThanEqual(String statusCode, LocalDateTime now);

    List<DrEvent> findAllByEventStatusCodeAndBaselineKwIsNull(String statusCode);

    List<DrEvent> findAllByEventStatusCodeAndSettleStatusCodeAndEventEndDateTimeLessThanOrderByEventStartDateTimeAsc(
            String statusCode, String settleStatusCode, LocalDateTime before);

    /** 연속 참여 판정에 쓴다. 참여할 때 예상 크레딧을 낼 때는 아직 진행 중·예정인 앞 캠페인도 들어간다 */
    @Query("select e.eventId from DrEvent e where e.site.siteUuid = :siteUuid and e.eventStatusCode <> 'CANCELED' " +
            "and e.eventStartDateTime < :start order by e.eventStartDateTime desc")
    List<Long> findIdsBefore(@Param("siteUuid") UUID siteUuid, @Param("start") LocalDateTime start);

    // 상태 전환은 "지금 상태가 맞을 때만" 바꾼다. 바뀐 줄 수가 1 이면 이번 실행이 전환한 것이다(두 번 실행 방지)
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update DrEvent e set e.eventStatusCode = :to where e.eventId = :eventId and e.eventStatusCode = :from")
    int changeStatus(@Param("eventId") Long eventId, @Param("from") String from, @Param("to") String to);

    /** 종료됐고 정산 전인 캠페인일 때만 기록된다(두 번 정산 방지). 바뀐 줄 수가 1 이면 이번 실행이 정산한 것이다 */
    @Modifying(flushAutomatically = true)
    @Query("update DrEvent e set e.settleStatusCode = :settleStatusCode, e.settledDateTime = :settledDateTime, " +
            "e.baselineKw = :baselineKw, e.actualKw = :actualKw, e.reductionKw = :reductionKw, " +
            "e.goalAchieved = :goalAchieved, e.participantCount = :participantCount " +
            "where e.eventId = :eventId and e.eventStatusCode = 'ENDED' and e.settleStatusCode = 'WAITING'")
    int recordSettlement(@Param("eventId") Long eventId, @Param("settleStatusCode") String settleStatusCode,
                         @Param("settledDateTime") LocalDateTime settledDateTime, @Param("baselineKw") Double baselineKw,
                         @Param("actualKw") Double actualKw, @Param("reductionKw") Double reductionKw,
                         @Param("goalAchieved") Boolean goalAchieved, @Param("participantCount") Integer participantCount);
}
