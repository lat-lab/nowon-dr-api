package com.companywe.communitydr.api.repository;

import com.companywe.communitydr.api.domain.SiteDrConfig;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface SiteDrConfigRepository extends JpaRepository<SiteDrConfig, UUID> {
    /** 같은 건물의 발령이 한 번에 하나씩 지나가게 줄을 잠그고 읽는다 */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from SiteDrConfig c where c.siteUuid = :siteUuid")
    Optional<SiteDrConfig> findByIdForUpdate(@Param("siteUuid") UUID siteUuid);
}
