package com.companywe.communitydr.api.repository;


import com.companywe.communitydr.api.domain.Users;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UsersRepository extends JpaRepository<Users, UUID> {
    Optional<Users> findByUserIdAndDelDateTimeIsNull(String userId);
    Optional<Users> findByUserUuidAndDelDateTimeIsNull(UUID userUuid);
    Optional<Users> findByKakaoIdAndDelDateTimeIsNull(String kakaoId);
    boolean existsByUserId(String userId);

    @Query("select u from Users u where u.site.siteUuid = :siteUuid and u.delDateTime is null and u.role = :role order by u.userName")
    List<Users> findOperatorsBySite(@Param("siteUuid") UUID siteUuid, @Param("role") String role);

    /** 승인된 주민만 (알림 수신 대상) */
    @Query("select u from Users u where u.site.siteUuid = :siteUuid and u.delDateTime is null " +
            "and u.role = 'MEMBER' and u.statusCode = 'APPROVED'")
    List<Users> findMembersBySite(@Param("siteUuid") UUID siteUuid);

    @Query("select u from Users u where u.section.sectionUuid = :sectionUuid and u.delDateTime is null " +
            "and u.role = 'MEMBER' and u.statusCode = 'APPROVED'")
    List<Users> findApprovedBySection(@Param("sectionUuid") UUID sectionUuid);

    /** 세대의 세대주 계정 (확인 중·승인). 세대당 1명이라 많아야 하나다 */
    @Query("select u from Users u where u.section.sectionUuid = :sectionUuid and u.delDateTime is null " +
            "and u.role = 'MEMBER' and u.householdRoleCode = 'HEAD' and u.statusCode in ('PENDING', 'APPROVED')")
    List<Users> findHeadsBySection(@Param("sectionUuid") UUID sectionUuid);
}
