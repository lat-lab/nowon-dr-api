package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.CreditHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface CreditHistoryRepository extends JpaRepository<CreditHistory, Long> {

    List<CreditHistory> findAllBySection_SectionUuidOrderByCreditDateDescCreditIdDesc(UUID sectionUuid);

    /**
     * 가입 크레딧을 바로 지급 완료로 넣는다 (paid_by 는 비어 있다). 세대당 한 번이라(dr_credit_signup_un) 이미 받았으면 0 을 돌려준다.
     * 확인과 저장을 한 문장으로 해서 같은 세대의 두 사람이 동시에 가입·승인되어도 한 줄만 들어가고 오류가 나지 않는다.
     */
    @Modifying
    @Query(value = "INSERT INTO dr_credit (section_id, user_id, type, amount, status, credit_date, confirmed_at, paid_at) " +
            "VALUES (:sectionUuid, :userUuid, 'SIGNUP', :amount, 'PAID', :creditDate, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP) " +
            "ON CONFLICT (section_id) WHERE type = 'SIGNUP' DO NOTHING", nativeQuery = true)
    int insertSignupCredit(@Param("sectionUuid") UUID sectionUuid, @Param("userUuid") UUID userUuid,
                           @Param("amount") int amount, @Param("creditDate") LocalDate creditDate);

    String FROM_PLACE = "FROM dr_credit c JOIN section s ON s.id = c.section_id JOIN section_group g ON g.id = s.group_id " +
            "WHERE g.place_id = :siteUuid";

    /** 정산 중·지급 대기·지급 완료 모두. 총 예산 한도를 볼 때 쓴다 */
    @Query(value = "SELECT coalesce(sum(c.amount), 0) " + FROM_PLACE, nativeQuery = true)
    long sumAmountByPlace(@Param("siteUuid") UUID siteUuid);

    /** 회원가입 + 첫 참여. 일회성 지급 한도를 볼 때 쓴다 */
    @Query(value = "SELECT coalesce(sum(c.amount), 0) " + FROM_PLACE + " AND c.type IN ('SIGNUP', 'FIRST')", nativeQuery = true)
    long sumOnetimeAmountByPlace(@Param("siteUuid") UUID siteUuid);

    /** [세대, 연속 참여 횟수]. 한 번 받은 단계를 다시 주지 않는 데 쓴다 */
    @Query("select c.section.sectionUuid, c.streakCount from CreditHistory c " +
            "where c.creditTypeCode = 'STREAK' and c.streakCount is not null and c.section.sectionUuid in :sectionUuids")
    List<Object[]> findStreakCountsPaid(@Param("sectionUuids") Collection<UUID> sectionUuids);

    /** 이 캠페인에서 이미 적립한 크레딧 (참여할 때 준 것을 정산 때 다시 주지 않는 데 쓴다) */
    List<CreditHistory> findAllByEvent_EventIdAndCreditTypeCodeIn(Long eventId, Collection<String> creditTypeCodes);

    @Modifying
    @Query("delete from CreditHistory c where c.event.eventId = :eventId and c.creditTypeCode in :creditTypeCodes")
    int deleteByEventAndTypes(@Param("eventId") Long eventId, @Param("creditTypeCodes") Collection<String> creditTypeCodes);
}
