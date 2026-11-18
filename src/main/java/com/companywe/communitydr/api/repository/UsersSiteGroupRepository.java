package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.domain.UsersSiteGroup;
import com.companywe.communitydr.api.domain.UsersSiteGroupPK;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface UsersSiteGroupRepository extends JpaRepository<UsersSiteGroup, UsersSiteGroupPK> {
    @Query("select g.site from UsersSiteGroup g where g.user.userUuid = :userUuid")
    List<Site> findSitesByUserUuid(@Param("userUuid") UUID userUuid);
}
