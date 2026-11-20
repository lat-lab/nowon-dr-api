package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.PermissionCd;
import com.companywe.communitydr.api.domain.Household;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.domain.SiteDrConfig;
import com.companywe.communitydr.api.dto.MainResponseDto;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.CommonException;
import com.companywe.communitydr.api.jwt.JwtPrincipal;
import com.companywe.communitydr.api.repository.HouseholdRepository;
import com.companywe.communitydr.api.repository.SiteDrConfigRepository;
import com.companywe.communitydr.api.repository.UsersSiteGroupRepository;
import com.companywe.communitydr.api.util.AuthenticationUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/** 메인 화면 조회. 참여자는 자기 세대의 건물, 운영자는 담당 건물을 본다 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class MainService {
    private final HouseholdRepository householdRepository;
    private final UsersSiteGroupRepository usersSiteGroupRepository;
    private final SiteDrConfigRepository siteDrConfigRepository;
    private final PowerStatusService powerStatusService;
    private final CampaignStatusService campaignStatusService;
    private final AdminCreditService adminCreditService;

    public MainResponseDto getMain() {
        JwtPrincipal principal = AuthenticationUtil.getPrincipal();
        UUID userUuid = UUID.fromString(principal.getUserUuid());
        boolean isMember = PermissionCd.MEMBER.getId().equals(principal.getPermissionId());
        LocalDateTime now = LocalDateTime.now();

        Site site = getLoginSite();
        UUID siteUuid = site.getSiteUuid();
        SiteDrConfig config = siteDrConfigRepository.findById(siteUuid).orElse(null);
        int householdCount = householdRepository.findAllBySite_SiteUuidAndDelFlagFalse(siteUuid).size();

        return MainResponseDto.builder()
                .siteUuid(siteUuid.toString())
                .siteName(site.getSiteName())
                .sponsorText(config == null ? null : config.getSponsorText())
                .householdCount(householdCount)
                .power(powerStatusService.getStatus(siteUuid.toString(), config, householdCount, now))
                .campaign(campaignStatusService.getStatus(siteUuid, isMember ? userUuid : null, now))
                .credit(isMember ? null : adminCreditService.getTotal(siteUuid))
                .build();
    }

    /** 로그인한 사용자의 건물 */
    private Site getLoginSite() {
        JwtPrincipal principal = AuthenticationUtil.getPrincipal();
        UUID userUuid = UUID.fromString(principal.getUserUuid());

        if (PermissionCd.MEMBER.getId().equals(principal.getPermissionId())) {
            return householdRepository.findByUser_UserUuid(userUuid)
                    .map(Household::getSite)
                    .orElseThrow(() -> new CommonException(ErrorCode.NOT_FOUND_SITE));
        }
        List<Site> sites = usersSiteGroupRepository.findSitesByUserUuid(userUuid);
        if (sites.isEmpty()) throw new CommonException(ErrorCode.NOT_FOUND_SITE);
        return sites.get(0);
    }
}
