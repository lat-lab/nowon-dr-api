package com.companywe.communitydr.api.jwt;

import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.ErrorResponseDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

/** 로그인은 했지만 권한이 없는 주소를 부른 경우 (예: 참여자가 /admin 호출) → 403 */
@Component
public class JwtAccessDeniedHandler implements AccessDeniedHandler {

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException accessDeniedException) throws IOException, ServletException {
        response.setStatus(HttpServletResponse.SC_FORBIDDEN);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");
        JwtExceptionHandlerFilter.ErrorResponse errorResponse = new JwtExceptionHandlerFilter.ErrorResponse(
                HttpServletResponse.SC_FORBIDDEN, new ErrorResponseDto(ErrorCode.FORBIDDEN));
        response.getWriter().write(new ObjectMapper().writeValueAsString(errorResponse));
    }
}
