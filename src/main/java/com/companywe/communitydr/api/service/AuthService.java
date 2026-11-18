package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.constant.PermissionCd;
import com.companywe.communitydr.api.domain.Household;
import com.companywe.communitydr.api.domain.Site;
import com.companywe.communitydr.api.domain.UserAccessLog;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.dto.LoginRequestDto;
import com.companywe.communitydr.api.dto.PasswordChangeRequestDto;
import com.companywe.communitydr.api.dto.TokenResponseDto;
import com.companywe.communitydr.api.dto.UserInfoResponseDto;
import com.companywe.communitydr.api.dto.WithdrawRequestDto;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.AuthException;
import com.companywe.communitydr.api.error.exception.CommonException;
import com.companywe.communitydr.api.error.exception.PermissionException;
import com.companywe.communitydr.api.error.exception.UserException;
import com.companywe.communitydr.api.repository.HouseholdRepository;
import com.companywe.communitydr.api.repository.UserAccessLogRepository;
import com.companywe.communitydr.api.repository.UsersRepository;
import com.companywe.communitydr.api.repository.UsersSiteGroupRepository;
import com.companywe.communitydr.api.util.AuthenticationUtil;
import com.companywe.communitydr.api.util.HashUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {
    private static final String LOGIN_TYPE_ADMIN = "ADMIN";

    private final UsersRepository usersRepository;
    private final HouseholdRepository householdRepository;
    private final UsersSiteGroupRepository usersSiteGroupRepository;
    private final UserAccessLogRepository userAccessLogRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    /**
     * 로그인. 비밀번호는 화면이 MD5 로 바꿔 보낸 값을 BCrypt 해시와 대조한다.
     * 아이디가 없거나, 비밀번호가 틀리거나, 다른 화면의 계정(참여자가 운영자 화면에서 로그인 등)이면
     * 모두 같은 오류를 돌려준다.
     */
    @Transactional
    public TokenResponseDto login(LoginRequestDto request, HttpServletRequest httpRequest) {
        if (isBlank(request.getUserId()) || isBlank(request.getPwd())) {
            log.warn("[login] 실패: 아이디 또는 비밀번호가 비어 있음 (loginType={})", request.getLoginType());
            throw new AuthException(ErrorCode.INVALID_PASSWD);
        }

        // 실패 이유는 화면에는 알려 주지 않고 서버 로그에만 남긴다 (비밀번호는 남기지 않는다)
        String userId = request.getUserId().trim();
        Users user = usersRepository.findByUserIdAndDelFlagFalse(userId).orElse(null);
        if (user == null) {
            log.warn("[login] 실패: 없는 아이디 (userId={}, loginType={})", userId, request.getLoginType());
            throw new AuthException(ErrorCode.INVALID_PASSWD);
        }

        if (user.getPwd() == null || !passwordEncoder.matches(request.getPwd(), user.getPwd())) {
            log.warn("[login] 실패: 비밀번호 불일치 (userId={}, loginType={}, MD5 형식={})",
                    userId, request.getLoginType(), HashUtil.isMd5Hex(request.getPwd()));
            throw new AuthException(ErrorCode.INVALID_PASSWD);
        }

        boolean isMember = PermissionCd.MEMBER.getId().equals(user.getPermission().getPermissionId());
        boolean isAdminScreen = LOGIN_TYPE_ADMIN.equalsIgnoreCase(request.getLoginType());
        if (isMember == isAdminScreen) {
            log.warn("[login] 실패: 다른 화면의 계정 (userId={}, loginType={})", userId, request.getLoginType());
            throw new AuthException(ErrorCode.INVALID_PASSWD);
        }

        user.updateLastLoginDateTime();
        saveAccessLog(user, CommCd.AcesAct.LOGIN, httpRequest);
        return tokenService.issue(user);
    }

    /** 토큰 재발급. 요청의 Authorization 에는 리프레시 토큰이 들어 있다(JwtFilter 가 검증). */
    @Transactional
    public TokenResponseDto reissue() {
        return tokenService.issue(getLoginUser());
    }

    @Transactional
    public void logout(HttpServletRequest httpRequest) {
        Users user = getLoginUser();
        tokenService.revoke(user);
        saveAccessLog(user, CommCd.AcesAct.LOGOUT, httpRequest);
    }

    public UserInfoResponseDto getUserInfo() {
        Users user = getLoginUser();
        Long permissionId = user.getPermission().getPermissionId();

        String siteUuid = null, siteName = null, dong = null, ho = null;
        if (PermissionCd.MEMBER.getId().equals(permissionId)) {
            Household household = householdRepository.findByUser_UserUuid(user.getUserUuid()).orElse(null);
            if (household != null) {
                siteUuid = household.getSite().getSiteUuid().toString();
                siteName = household.getSite().getSiteName();
                dong = household.getDong();
                ho = household.getHo();
            }
        } else {
            List<Site> sites = usersSiteGroupRepository.findSitesByUserUuid(user.getUserUuid());
            if (!sites.isEmpty()) {
                siteUuid = sites.get(0).getSiteUuid().toString();
                siteName = sites.get(0).getSiteName();
            }
        }

        return UserInfoResponseDto.builder()
                .userUuid(user.getUserUuid().toString())
                .userId(user.getUserId())
                .userName(user.getUserName())
                .permissionId(permissionId)
                .permissionName(user.getPermission().getPermissionName())
                .loginTypeCode(user.getLoginTypeCode())
                .notiUseFlag(user.getNotiUseFlag())
                .siteUuid(siteUuid)
                .siteName(siteName)
                .dong(dong)
                .ho(ho)
                .build();
    }

    /** 비밀번호 변경: 기존 비밀번호가 맞아야 한다. */
    @Transactional
    public void changePassword(PasswordChangeRequestDto request) {
        if (!HashUtil.isMd5Hex(request.getNewPwd())) {
            throw new CommonException(ErrorCode.INVALID_PARAMETER);
        }
        Users user = getLoginUser();
        if (user.getPwd() != null
                && (isBlank(request.getCurrentPwd()) || !passwordEncoder.matches(request.getCurrentPwd(), user.getPwd()))) {
            throw new UserException(ErrorCode.INVALID_CURRENT_PASSWD);
        }
        user.updatePwd(passwordEncoder.encode(request.getNewPwd().toLowerCase()));
    }

    /**
     * 회원 탈퇴(참여자만). 세대와의 연결을 끊어 그 세대가 다시 가입할 수 있게 한다.
     * 크레딧과 참여 내역은 지우지 않는다.
     */
    @Transactional
    public void withdraw(WithdrawRequestDto request, HttpServletRequest httpRequest) {
        Users user = getLoginUser();
        if (!PermissionCd.MEMBER.getId().equals(user.getPermission().getPermissionId())) {
            throw new PermissionException(ErrorCode.NOT_GRANTED_PERMISSION);
        }
        if (user.getPwd() != null
                && (request == null || isBlank(request.getPwd()) || !passwordEncoder.matches(request.getPwd(), user.getPwd()))) {
            throw new UserException(ErrorCode.INVALID_CURRENT_PASSWD);
        }

        saveAccessLog(user, CommCd.AcesAct.WITHDRAW, httpRequest);
        householdRepository.findByUser_UserUuid(user.getUserUuid()).ifPresent(Household::leave);
        tokenService.revoke(user);
        user.withdraw();
    }

    private Users getLoginUser() {
        return usersRepository.findByUserUuidAndDelFlagFalse(AuthenticationUtil.getUserUuid())
                .orElseThrow(() -> new UserException(ErrorCode.NOT_FOUND_USER));
    }

    private void saveAccessLog(Users user, String action, HttpServletRequest httpRequest) {
        String forwarded = httpRequest.getHeader("X-Forwarded-For");
        String ip = isBlank(forwarded) ? httpRequest.getRemoteAddr() : forwarded.split(",")[0].trim();
        userAccessLogRepository.save(UserAccessLog.builder()
                .url(httpRequest.getRequestURI())
                .urlMethod(httpRequest.getMethod())
                .acesActCd(action)
                .ip(ip.length() > 45 ? ip.substring(0, 45) : ip)
                .userId(user.getUserId())
                .userName(user.getUserName())
                .pId(user.getPermission().getPermissionId())
                .pName(user.getPermission().getPermissionName())
                .build());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
