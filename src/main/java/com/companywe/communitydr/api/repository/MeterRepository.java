package com.companywe.communitydr.api.repository;


import com.companywe.communitydr.api.domain.Meter;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MeterRepository extends JpaRepository<Meter, Long> {
    Optional<Meter> findByMeterNo(String meterNo);
    List<Meter> findAllBySite_SiteUuidAndActiveFlagTrue(UUID siteUuid);
}
