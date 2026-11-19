package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.DrEventParticipationGuide;
import com.companywe.communitydr.api.domain.DrEventParticipationGuidePK;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface DrEventParticipationGuideRepository extends JpaRepository<DrEventParticipationGuide, DrEventParticipationGuidePK> {
    List<DrEventParticipationGuide> findAllByParticipationId(Long participationId);

    @Query("select g.participationId, count(g) from DrEventParticipationGuide g " +
            "where g.participationId in :participationIds group by g.participationId")
    List<Object[]> countByParticipationIds(@Param("participationIds") Collection<Long> participationIds);
}
