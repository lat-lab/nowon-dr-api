package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.domain.Section;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.UserException;
import com.companywe.communitydr.api.repository.UsersRepository;
import com.companywe.communitydr.api.util.AuthenticationUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 로그인한 계정과 그 세대·건물. 승인 여부는 여기서 보지 않는다(MemberApprovalInterceptor) */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class LoginUserService {

    private final UsersRepository usersRepository;

    public Users getUser() {
        return usersRepository.findByUserUuidAndDelDateTimeIsNull(AuthenticationUtil.getUserUuid())
                .orElseThrow(() -> new UserException(ErrorCode.NOT_FOUND_USER));
    }

    /** 크레딧과 참여는 이 세대(호) 단위로 묶인다 */
    public Section getSection() {
        return getSection(getUser());
    }

    public Section getSection(Users user) {
        if (user.getSection() == null) throw new UserException(ErrorCode.NOT_FOUND_HOUSEHOLD);
        return user.getSection();
    }

    public Site getMemberSite() {
        Users user = getUser();
        if (user.getSite() == null) throw new UserException(ErrorCode.NOT_FOUND_SITE);
        return user.getSite();
    }
}
