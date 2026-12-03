package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.domain.SiteDrConfig;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.dto.MainResponseDto;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.CommonException;
import com.companywe.communitydr.api.repository.SectionRepository;
import com.companywe.communitydr.api.repository.SiteDrConfigRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.UUID;

/** 메인 화면 조회. 주민은 자기 세대의 건물, 운영자는 맡은 건물과 크레딧 합계를 본다 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MainService {

    private final LoginUserService loginUserService;
    private final OperatorSiteService operatorSiteService;
    private final SiteDrConfigRepository siteDrConfigRepository;
    private final SectionRepository sectionRepository;
    private final PowerStatusService powerStatusService;
    private final CampaignStatusService campaignStatusService;
    private final AdminCreditService adminCreditService;

    public MainResponseDto getMain() {
        LocalDateTime now = LocalDateTime.now();
        Users user = loginUserService.getUser();
        Site site = getLoginSite(user);
        UUID siteUuid = site.getSiteUuid();

        SiteDrConfig config = siteDrConfigRepository.findById(siteUuid).orElse(null);
        // 참여 가능 세대 수 = 건물의 전체 세대 수
        int householdCount = (int) sectionRepository.countHouseholds(siteUuid);

        return MainResponseDto.builder()
                .siteUuid(siteUuid.toString())
                .siteName(site.getSiteName())
                .sponsorText(config == null ? null : config.getSponsorText())
                .householdCount(householdCount)
                .power(powerStatusService.getStatus(siteUuid, config, householdCount, now))
                .campaign(campaignStatusService.getStatus(siteUuid, user.isMember() ? user : null, now))
                .credit(user.isMember() ? null : adminCreditService.getTotal(siteUuid))
                .build();
    }

    private Site getLoginSite(Users user) {
        if (!user.isMember()) return operatorSiteService.getSite();
        if (user.getSite() == null) throw new CommonException(ErrorCode.NOT_FOUND_SITE);
        return user.getSite();
    }
}
