package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.DrEventParticipation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DrEventParticipationRepository extends JpaRepository<DrEventParticipation, Long> {

    Optional<DrEventParticipation> findByEvent_EventIdAndUser_UserUuid(Long eventId, UUID userUuid);

    boolean existsByEvent_EventIdAndUser_UserUuid(Long eventId, UUID userUuid);

    long countByEvent_EventId(Long eventId);

    @Query("select p from DrEventParticipation p join fetch p.user left join fetch p.household " +
            "where p.event.eventId = :eventId order by p.participationDateTime asc")
    List<DrEventParticipation> findAllWithUserByEventId(@Param("eventId") Long eventId);

    /** 이 캠페인보다 먼저 끝난 캠페인에 참여한 적이 있는지 (첫 참여 판정) */
    @Query("select count(p) > 0 from DrEventParticipation p where p.user.userUuid = :userUuid " +
            "and p.event.eventStatusCode = 'ENDED' and p.event.eventStartDateTime < :start")
    boolean existsEarlierParticipation(@Param("userUuid") UUID userUuid, @Param("start") LocalDateTime start);
}
