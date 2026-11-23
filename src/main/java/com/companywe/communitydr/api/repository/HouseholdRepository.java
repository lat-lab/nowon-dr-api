package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.Household;
import com.companywe.communitydr.api.domain.Users;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HouseholdRepository extends JpaRepository<Household, Long> {
    Optional<Household> findBySite_SiteUuidAndDongAndHoAndDelFlagFalse(UUID siteUuid, String dong, String ho);

    List<Household> findAllBySite_SiteUuidAndDelFlagFalse(UUID siteUuid);

    Optional<Household> findByUser_UserUuid(UUID userUuid);

    Optional<Household> findByHouseholdIdAndDelFlagFalse(Long householdId);

    /** 가입: 아직 계정이 연결되지 않은 세대에만 연결한다. 바뀐 줄 수가 0 이면 그 사이 다른 계정이 먼저 가입한 것이다.
     *  한꺼번에 고치는 질의라 수정 일시·수정자를 직접 넣는다 */
    @Modifying(flushAutomatically = true)
    @Query("update Household h set h.user = :user, h.joinDateTime = :now, h.uptDateTime = :now, h.uptUserId = :uptUserId " +
            "where h.householdId = :householdId and h.user is null")
    int joinIfEmpty(@Param("householdId") Long householdId, @Param("user") Users user, @Param("now") LocalDateTime now,
                    @Param("uptUserId") String uptUserId);
}
