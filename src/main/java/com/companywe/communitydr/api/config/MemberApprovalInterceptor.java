package com.companywe.communitydr.api.config;

import com.companywe.communitydr.api.constant.CommCd;
import com.companywe.communitydr.api.domain.Users;
import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.UserException;
import com.companywe.communitydr.api.repository.UsersRepository;
import com.companywe.communitydr.api.util.AuthenticationUtil;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/** 주민 화면(/app/**)은 승인된 주민만 쓸 수 있다. 확인 중·반려 계정은 로그인은 되지만 이 주소들은 부를 수 없다 */
@Component
@RequiredArgsConstructor
public class MemberApprovalInterceptor implements HandlerInterceptor {

    private final UsersRepository usersRepository;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) return true;
        Users user = usersRepository.findByUserUuidAndDelDateTimeIsNull(AuthenticationUtil.getUserUuid())
                .orElseThrow(() -> new UserException(ErrorCode.NOT_FOUND_USER));
        if (CommCd.UserStat.APPROVED.equals(user.getStatusCode())) return true;
        if (CommCd.UserStat.REJECTED.equals(user.getStatusCode())) throw new UserException(ErrorCode.SIGNUP_REJECTED);
        throw new UserException(ErrorCode.SIGNUP_PENDING);
    }
}
