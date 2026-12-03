package com.companywe.communitydr.api.service;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.constant.PermissionCd;
import com.companywe.communitydr.api.domain.Resident;
import com.companywe.communitydr.api.domain.Section;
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
import com.companywe.communitydr.api.repository.ResidentRepository;
import com.companywe.communitydr.api.repository.UserAccessLogRepository;
import com.companywe.communitydr.api.repository.UsersRepository;
import com.companywe.communitydr.api.util.AuthenticationUtil;
import com.companywe.communitydr.api.util.HashUtil;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {
    private static final String LOGIN_TYPE_ADMIN = "ADMIN";

    private final UsersRepository usersRepository;
    private final ResidentRepository residentRepository;
    private final UserAccessLogRepository userAccessLogRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final OperatorSiteService operatorSiteService;

    /** 비밀번호는 화면이 MD5 로 바꿔 보낸 값을 BCrypt 해시와 대조한다. 확인 중·반려된 주민도 로그인은 된다(확인 중 화면을 보여 주려고) */
    @Transactional
    public TokenResponseDto login(LoginRequestDto request, HttpServletRequest httpRequest) {
        if (isBlank(request.getUserId()) || isBlank(request.getPwd())) {
            log.warn("[login] 실패: 아이디 또는 비밀번호가 비어 있음 (loginType={})", request.getLoginType());
            throw new AuthException(ErrorCode.INVALID_PASSWD);
        }

        // 실패 이유가 무엇이든 화면에는 같은 오류를 주고 서버 로그에만 남긴다 (비밀번호는 남기지 않는다)
        String userId = request.getUserId().trim();
        Users user = usersRepository.findByUserIdAndDelDateTimeIsNull(userId).orElse(null);
        if (user == null) {
            log.warn("[login] 실패: 없는 아이디 (userId={}, loginType={})", userId, request.getLoginType());
            throw new AuthException(ErrorCode.INVALID_PASSWD);
        }

        if (user.getPwd() == null || !passwordEncoder.matches(request.getPwd(), user.getPwd())) {
            log.warn("[login] 실패: 비밀번호 불일치 (userId={}, loginType={}, MD5 형식={})",
                    userId, request.getLoginType(), HashUtil.isMd5Hex(request.getPwd()));
            throw new AuthException(ErrorCode.INVALID_PASSWD);
        }

        boolean isMember = user.isMember();
        boolean isAdminScreen = LOGIN_TYPE_ADMIN.equalsIgnoreCase(request.getLoginType());
        if (isMember == isAdminScreen) {
            log.warn("[login] 실패: 다른 화면의 계정 (userId={}, loginType={})", userId, request.getLoginType());
            throw new AuthException(ErrorCode.INVALID_PASSWD);
        }

        user.updateLastLoginDateTime();
        saveAccessLog(user, CommCd.AcesAct.LOGIN, httpRequest);
        return tokenService.issue(user);
    }

    /** 요청의 Authorization 에는 리프레시 토큰이 들어 있다(JwtFilter 가 검증) */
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
        PermissionCd permission = user.getPermissionCd();
        Section section = user.getSection();
        Site site = user.getSite();
        // 통합 운영자는 맡은 건물이 따로 없어, 운영자 화면이 보여 주는 건물(첫 번째)을 알려 준다
        if (site == null && !user.isMember()) {
            site = operatorSiteService.getSites().stream().findFirst().orElse(null);
        }

        return UserInfoResponseDto.builder()
                .userUuid(user.getUserUuid().toString())
                .userId(user.getUserId())
                .userName(user.getUserName())
                .permissionId(permission == null ? null : permission.getId())
                .permissionName(permission == null ? null : permission.name())
                .loginTypeCode(user.getLoginTypeCode())
                .notiUseFlag(user.getNotiUseFlag())
                .siteUuid(site == null ? null : site.getSiteUuid().toString())
                .siteName(site == null ? null : site.getSiteName())
                .dong(section == null ? null : section.getDong())
                .ho(section == null ? null : section.getHo())
                .statusCode(user.getStatusCode())
                .joinRouteCode(user.getJoinRouteCode())
                .rejectReason(user.getRejectReason())
                .build();
    }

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

    /** 참여자만. 명단 줄과의 연결을 끊어 다시 가입할 수 있게 한다. 크레딧과 참여 내역은 세대에 남는다 */
    @Transactional
    public void withdraw(WithdrawRequestDto request, HttpServletRequest httpRequest) {
        Users user = getLoginUser();
        if (!user.isMember()) {
            throw new PermissionException(ErrorCode.NOT_GRANTED_PERMISSION);
        }
        if (user.getPwd() != null
                && (request == null || isBlank(request.getPwd()) || !passwordEncoder.matches(request.getPwd(), user.getPwd()))) {
            throw new UserException(ErrorCode.INVALID_CURRENT_PASSWD);
        }

        saveAccessLog(user, CommCd.AcesAct.WITHDRAW, httpRequest);
        residentRepository.findAllByUser_UserUuid(user.getUserUuid()).forEach(Resident::unlink);
        tokenService.revoke(user);
        user.withdraw();
    }

    private Users getLoginUser() {
        return usersRepository.findByUserUuidAndDelDateTimeIsNull(AuthenticationUtil.getUserUuid())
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
                .userUuid(user.getUserUuid())
                .userId(user.getUserId())
                .userName(user.getUserName())
                .role(user.getRole())
                .build());
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
