package com.companywe.communitydr.api.repository;


import com.companywe.communitydr.api.domain.Section;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 세대는 건물인 동("…동") 아래에 있고 이름이 "…호"인 줄만 가리킨다 */
public interface SectionRepository extends JpaRepository<Section, UUID> {

    @Query("select s from Section s join fetch s.group g where g.site.siteUuid = :siteUuid " +
            "and g.buildingFlag = true and g.groupName like '%동' and s.sectionName like '%호'")
    List<Section> findHouseholds(@Param("siteUuid") UUID siteUuid);

    /** groupName 은 "101동", sectionName 은 "304호" 꼴 */
    @Query("select s from Section s join fetch s.group g where g.site.siteUuid = :siteUuid " +
            "and g.buildingFlag = true and g.groupName = :groupName and s.sectionName = :sectionName")
    Optional<Section> findHousehold(@Param("siteUuid") UUID siteUuid, @Param("groupName") String groupName,
                                    @Param("sectionName") String sectionName);

    @Query("select count(s) from Section s where s.group.site.siteUuid = :siteUuid " +
            "and s.group.buildingFlag = true and s.group.groupName like '%동' and s.sectionName like '%호'")
    long countHouseholds(@Param("siteUuid") UUID siteUuid);
}
