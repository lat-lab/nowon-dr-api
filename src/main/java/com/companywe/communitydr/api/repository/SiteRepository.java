package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.Site;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface SiteRepository extends JpaRepository<Site, UUID> {
    List<Site> findAllByDelFlagFalseOrderBySiteNameAsc();

    Optional<Site> findBySiteUuidAndDelFlagFalse(UUID siteUuid);
}
