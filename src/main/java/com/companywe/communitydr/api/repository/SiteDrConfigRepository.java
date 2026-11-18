package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.SiteDrConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface SiteDrConfigRepository extends JpaRepository<SiteDrConfig, UUID> {
}
