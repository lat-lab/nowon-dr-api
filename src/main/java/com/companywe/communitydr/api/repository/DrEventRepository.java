package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.DrEvent;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DrEventRepository extends JpaRepository<DrEvent, Long> {

    /** 건물의 예정·진행 캠페인 (시작이 빠른 순) */
    List<DrEvent> findAllBySite_SiteUuidAndEventStatusCodeInOrderByEventStartDateTimeAsc(UUID siteUuid, Collection<String> statusCodes);

    /** 건물의 이벤트를 상태로 골라 최근 것부터 (이벤트 이력) */
    @Query(value = "select e from DrEvent e join fetch e.site where e.site.siteUuid = :siteUuid and e.eventStatusCode in :statusCodes " +
            "order by e.eventStartDateTime desc, e.eventId desc",
            countQuery = "select count(e) from DrEvent e where e.site.siteUuid = :siteUuid and e.eventStatusCode in :statusCodes")
    Page<DrEvent> findHistory(@Param("siteUuid") UUID siteUuid, @Param("statusCodes") Collection<String> statusCodes, Pageable pageable);

    long countBySite_SiteUuidAndEventStatusCode(UUID siteUuid, String statusCode);

    /** 시간이 겹치는 캠페인이 있는지 (취소된 것은 제외) */
    @Query("select count(e) > 0 from DrEvent e where e.site.siteUuid = :siteUuid and e.eventStatusCode <> 'CANCELED' " +
            "and e.eventStartDateTime < :end and e.eventEndDateTime > :start")
    boolean existsOverlapped(@Param("siteUuid") UUID siteUuid, @Param("start") LocalDateTime start, @Param("end") LocalDateTime end);

    /** 기간 안의 캠페인 (취소된 것은 제외). 기준부하 참고일에서 발령일을 빼는 데 쓴다 */
    @Query("select e from DrEvent e where e.site.siteUuid = :siteUuid and e.eventStatusCode <> 'CANCELED' " +
            "and e.eventStartDateTime >= :from and e.eventStartDateTime < :to")
    List<DrEvent> findAllActiveBetween(@Param("siteUuid") UUID siteUuid, @Param("from") LocalDateTime from, @Param("to") LocalDateTime to);

    List<DrEvent> findAllByEventStatusCodeAndEventStartDateTimeLessThanEqual(String statusCode, LocalDateTime now);

    List<DrEvent> findAllByEventStatusCodeAndEventEndDateTimeLessThanEqual(String statusCode, LocalDateTime now);

    /** 종료됐지만 아직 정산하지 않은 캠페인 */
    List<DrEvent> findAllByEventStatusCodeAndSettlementAmountIsNullAndEventEndDateTimeLessThanEqual(String statusCode, LocalDateTime time);

    /** 이 캠페인 바로 앞에 끝난 캠페인 (연속 참여 판정) */
    Optional<DrEvent> findFirstBySite_SiteUuidAndEventStatusCodeAndEventStartDateTimeLessThanOrderByEventStartDateTimeDesc(
            UUID siteUuid, String statusCode, LocalDateTime start);

    // 상태 전환은 "지금 상태가 맞을 때만" 바꾼다. 바뀐 줄 수가 1 이면 이번 실행이 전환한 것이다(두 번 실행 방지)
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update DrEvent e set e.eventStatusCode = :to where e.eventId = :eventId and e.eventStatusCode = :from")
    int changeStatus(@Param("eventId") Long eventId, @Param("from") String from, @Param("to") String to);

    /** 정산 결과 기록. 아직 정산하지 않은 종료 캠페인일 때만 기록된다(두 번 정산 방지) */
    @Modifying(flushAutomatically = true)
    @Query("update DrEvent e set e.cblKw = :cblKw, e.reductionKw = :reductionKw, e.reductionKwh = :reductionKwh, " +
            "e.settlementAmount = :settlementAmount, e.participantCount = :participantCount, e.perCredit = :perCredit " +
            "where e.eventId = :eventId and e.eventStatusCode = 'ENDED' and e.settlementAmount is null")
    int recordSettlement(@Param("eventId") Long eventId, @Param("cblKw") Double cblKw, @Param("reductionKw") Double reductionKw,
                         @Param("reductionKwh") Double reductionKwh, @Param("settlementAmount") Integer settlementAmount,
                         @Param("participantCount") Integer participantCount, @Param("perCredit") Integer perCredit);
}
