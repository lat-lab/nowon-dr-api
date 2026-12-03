package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.DrEvent;
import com.companywe.communitydr.api.domain.DrEventParticipation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** 캠페인 참여. 참여는 세대(section) 단위이고 한 캠페인에 세대당 한 줄이다 (누가 눌렀든 세대에 하나) */
public interface DrEventParticipationRepository extends JpaRepository<DrEventParticipation, Long> {

    Optional<DrEventParticipation> findByEvent_EventIdAndSection_SectionUuid(Long eventId, UUID sectionUuid);

    long countByEvent_EventId(Long eventId);

    @Query("select e from DrEventParticipation p join p.event e join fetch e.site where p.section.sectionUuid = :sectionUuid " +
            "and e.eventStatusCode = 'ENDED' and e.settleStatusCode = 'WAITING' order by e.eventStartDateTime desc")
    List<DrEvent> findEventsToSettle(@Param("sectionUuid") UUID sectionUuid);

    @Query("select p from DrEventParticipation p join fetch p.user join fetch p.section s join fetch s.group " +
            "where p.event.eventId = :eventId order by p.participationDateTime asc")
    List<DrEventParticipation> findAllWithUserByEventId(@Param("eventId") Long eventId);

    /** 참여한 줄 [캠페인 차수, 세대]. 연속 참여 판정에 쓴다 */
    @Query("select p.event.eventId, p.section.sectionUuid from DrEventParticipation p " +
            "where p.event.eventId in :eventIds and p.section.sectionUuid in :sectionUuids")
    List<Object[]> findEventAndSectionIn(@Param("eventIds") Collection<Long> eventIds,
                                         @Param("sectionUuids") Collection<UUID> sectionUuids);

    @Query("select distinct p.section.sectionUuid from DrEventParticipation p where p.section.sectionUuid in :sectionUuids " +
            "and p.event.eventStatusCode <> 'CANCELED' and p.event.eventStartDateTime < :start")
    List<UUID> findSectionUuidsWithEarlierParticipation(@Param("sectionUuids") Collection<UUID> sectionUuids,
                                                        @Param("start") LocalDateTime start);
}
