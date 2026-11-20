package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.Users;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UsersRepository extends JpaRepository<Users, UUID> {
    Optional<Users> findByUserIdAndDelFlagFalse(String userId);

    Optional<Users> findByUserUuidAndDelFlagFalse(UUID userUuid);

    Optional<Users> findByKakaoIdAndDelFlagFalse(String kakaoId);

    boolean existsByUserId(String userId);

    /** 건물을 담당하는 운영자 중 해당 권한인 계정 */
    @Query("select g.user from UsersSiteGroup g where g.site.siteUuid = :siteUuid and g.user.delFlag = false " +
            "and g.user.permission.permissionId = :permissionId order by g.user.userName")
    List<Users> findOperatorsBySite(@Param("siteUuid") UUID siteUuid, @Param("permissionId") Long permissionId);

    /** 건물의 가입 세대 계정 (알람 수신 대상) */
    @Query("select h.user from Household h where h.site.siteUuid = :siteUuid and h.delFlag = false " +
            "and h.user is not null and h.user.delFlag = false")
    List<Users> findMembersBySite(@Param("siteUuid") UUID siteUuid);
}
