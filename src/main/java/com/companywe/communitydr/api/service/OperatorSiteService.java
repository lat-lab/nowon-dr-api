package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.CommonException;
import com.companywe.communitydr.api.repository.UsersSiteGroupRepository;
import com.companywe.communitydr.api.util.AuthenticationUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** 로그인한 운영자가 담당하는 건물 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OperatorSiteService {
    private final UsersSiteGroupRepository usersSiteGroupRepository;

    public List<Site> getSites() {
        return usersSiteGroupRepository.findSitesByUserUuid(AuthenticationUtil.getUserUuid());
    }

    /** 운영자 화면이 보여 주는 건물. 건물은 한 곳이므로 담당 건물의 첫 번째를 쓴다 */
    public Site getSite() {
        List<Site> sites = getSites();
        if (sites.isEmpty()) throw new CommonException(ErrorCode.NOT_FOUND_SITE);
        return sites.get(0);
    }
}
