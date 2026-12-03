package com.companywe.communitydr.api.util;

import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.AuthException;
import com.companywe.communitydr.api.jwt.JwtPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.UUID;

public final class AuthenticationUtil {
    private AuthenticationUtil() {}

    public static JwtPrincipal getPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof JwtPrincipal principal)) {
            throw new AuthException(ErrorCode.UNAUTHORIZED);
        }
        return principal;
    }

    public static UUID getUserUuid() {
        return UUID.fromString(getPrincipal().getUserUuid());
    }
}
