package com.companywe.communitydr.api.repository;


import com.companywe.communitydr.api.domain.Site;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.UUID;

public interface SiteRepository extends JpaRepository<Site, UUID> {
    @Query("SELECT s FROM Site s WHERE s.siteUuid IN (SELECT c.siteUuid FROM SiteDrConfig c) ORDER BY s.siteName ASC")
    List<Site> findAllDrSites();
}
