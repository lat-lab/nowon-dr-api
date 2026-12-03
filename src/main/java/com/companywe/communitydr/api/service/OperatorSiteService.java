package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.CommonException;
import com.companywe.communitydr.api.error.exception.UserException;
import com.companywe.communitydr.api.repository.SiteRepository;
import com.companywe.communitydr.api.repository.UsersRepository;
import com.companywe.communitydr.api.util.AuthenticationUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class OperatorSiteService {

    private final UsersRepository usersRepository;
    private final SiteRepository siteRepository;

    /** 건물 운영자는 맡은 건물(dr_user.place_id) 하나, 통합 운영자는 DR 을 하는 모든 건물 */
    public List<Site> getSites() {
        Users user = usersRepository.findByUserUuidAndDelDateTimeIsNull(AuthenticationUtil.getUserUuid())
                .orElseThrow(() -> new UserException(ErrorCode.NOT_FOUND_USER));
        if (user.getSite() != null) return List.of(user.getSite());
        return siteRepository.findAllDrSites();
    }

    /** 운영자 화면이 보여 주는 건물. 건물은 한 곳이므로 첫 번째를 쓴다 */
    public Site getSite() {
        List<Site> sites = getSites();
        if (sites.isEmpty()) throw new CommonException(ErrorCode.NOT_FOUND_SITE);
        return sites.get(0);
    }
}
