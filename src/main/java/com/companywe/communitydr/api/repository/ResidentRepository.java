package com.companywe.communitydr.api.repository;


import com.companywe.communitydr.api.domain.Resident;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ResidentRepository extends JpaRepository<Resident, Long> {

    List<Resident> findAllBySection_SectionUuidAndDelDateTimeIsNull(UUID sectionUuid);

    @Query("select r from Resident r join fetch r.section s join fetch s.group g " +
            "where g.site.siteUuid = :siteUuid and r.delDateTime is null")
    List<Resident> findAllBySite(@Param("siteUuid") UUID siteUuid);

    Optional<Resident> findByResidentIdAndDelDateTimeIsNull(Long residentId);

    List<Resident> findAllByUser_UserUuid(UUID userUuid);

    /** 가입 대조용. 같은 줄에 두 계정이 동시에 연결되지 않게 세대의 명단을 잠그고 읽는다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Resident r where r.section.sectionUuid = :sectionUuid and r.delDateTime is null order by r.residentId")
    List<Resident> findAllBySectionForUpdate(@Param("sectionUuid") UUID sectionUuid);
}
