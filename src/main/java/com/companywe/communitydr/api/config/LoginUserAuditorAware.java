package com.companywe.communitydr.api.config;

import com.companywe.communitydr.api.jwt.JwtPrincipal;
import org.springframework.data.domain.AuditorAware;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

public class LoginUserAuditorAware implements AuditorAware<String> {

    @Override
    public Optional<String> getCurrentAuditor() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        // 로그인하지 않은 요청(회원가입 등)과 스케줄러에서는 작성자를 남기지 않는다
        if (authentication == null
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof JwtPrincipal principal)) return Optional.empty();

        return Optional.of(principal.getUserId());
    }
}
