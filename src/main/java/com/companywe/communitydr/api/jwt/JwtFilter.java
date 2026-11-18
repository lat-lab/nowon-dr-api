package com.companywe.communitydr.api.jwt;

import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.exception.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.GenericFilterBean;

import java.io.IOException;

@RequiredArgsConstructor
public class JwtFilter extends GenericFilterBean {
    private final JwtUtil jwtUtil;

    public static final String AUTHORIZATION_HEADER = "Authorization";

    /** 토큰 없이 부를 수 있는 주소. SecurityConfig 도 이 목록을 쓴다. */
    public static final String[] PERMIT_ALL = {
            "/",
            "/api",
            "/auth/login",
            "/auth/signup",
            "/auth/signup/**",
            "/auth/terms/**",
            "/auth/kakao/**",
    };

    private static final AntPathMatcher PATH_MATCHER = new AntPathMatcher();

    @Override
    public void doFilter(ServletRequest request,
                         ServletResponse response,
                         FilterChain chain) throws IOException, ServletException, JwtException {

        HttpServletRequest httpServletRequest = (HttpServletRequest) request;
        String jwt = resolveToken(httpServletRequest);
        String requestURI = httpServletRequest.getRequestURI();
        Boolean isRefrshToken = false;

        if (!isPermitAll(requestURI)) { // token 없이 요청 제외
            if (requestURI.equals("/auth/reissue")) isRefrshToken = true;
            if (StringUtils.hasText(jwt) && jwtUtil.validateToken(jwt, isRefrshToken)) {
                Authentication authentication = jwtUtil.getAuthentication(jwt);
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } else {
                throw new JwtException(ErrorCode.FAILURE_JWT_VERIFIED);
            }
        }

        chain.doFilter(request, response);
    }

    private boolean isPermitAll(String requestURI) {
        for (String pattern : PERMIT_ALL) {
            if (PATH_MATCHER.match(pattern, requestURI)) return true;
        }
        return false;
    }

    private String resolveToken(HttpServletRequest request) {
        String jwt = null;
        String bearerToken = request.getHeader(AUTHORIZATION_HEADER);
        if (StringUtils.hasText(bearerToken) && bearerToken.startsWith("Bearer ")) {
            jwt = bearerToken.substring(7);
        }
        return jwt;
    }
}
