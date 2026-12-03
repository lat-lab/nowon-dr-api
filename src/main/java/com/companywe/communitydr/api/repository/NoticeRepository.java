package com.companywe.communitydr.api.repository;


import com.companywe.communitydr.api.domain.Notice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NoticeRepository extends JpaRepository<Notice, Long> {
    List<Notice> findAllBySite_SiteUuidAndDelDateTimeIsNullOrderByNoticeIdDesc(UUID siteUuid);
    Optional<Notice> findByNoticeIdAndSite_SiteUuidAndDelDateTimeIsNull(Long noticeId, UUID siteUuid);
}
