package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.Household;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface HouseholdRepository extends JpaRepository<Household, Long> {
    Optional<Household> findBySite_SiteUuidAndDongAndHoAndDelFlagFalse(UUID siteUuid, String dong, String ho);

    List<Household> findAllBySite_SiteUuidAndDelFlagFalse(UUID siteUuid);

    Optional<Household> findByUser_UserUuid(UUID userUuid);

    Optional<Household> findByHouseholdIdAndDelFlagFalse(Long householdId);
}
