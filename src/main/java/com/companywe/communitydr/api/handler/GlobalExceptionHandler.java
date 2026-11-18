package com.companywe.communitydr.api.handler;

import com.companywe.communitydr.api.error.ErrorCode;
import com.companywe.communitydr.api.error.ErrorResponseDto;
import com.companywe.communitydr.api.error.exception.AuthException;
import com.companywe.communitydr.api.error.exception.CommonException;
import com.companywe.communitydr.api.error.exception.JwtException;
import com.companywe.communitydr.api.error.exception.PermissionException;
import com.companywe.communitydr.api.error.exception.UserException;
import com.companywe.xergy.commons.ResponseDto;
import com.companywe.xergy.commons.ResponseUtil;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(AuthException.class)
    public ResponseEntity<ResponseDto> handleAuthException(AuthException e) {
        ErrorResponseDto errorResponse = new ErrorResponseDto(e.getErrorCode());
        return ResponseUtil.ERROR(HttpServletResponse.SC_BAD_REQUEST, errorResponse);
    }

    @ExceptionHandler(CommonException.class)
    public ResponseEntity<ResponseDto> handleCommonException(CommonException e) {
        ErrorResponseDto errorResponse = new ErrorResponseDto(e.getErrorCode());
        return ResponseUtil.ERROR(HttpServletResponse.SC_BAD_REQUEST, errorResponse);
    }

    @ExceptionHandler(PermissionException.class)
    public ResponseEntity<ResponseDto> handlePermissionException(PermissionException e) {
        ErrorResponseDto errorResponse = new ErrorResponseDto(e.getErrorCode());
        return ResponseUtil.ERROR(HttpServletResponse.SC_BAD_REQUEST, errorResponse);
    }

    @ExceptionHandler(UserException.class)
    public ResponseEntity<ResponseDto> handleUserException(UserException e) {
        ErrorResponseDto errorResponse = new ErrorResponseDto(e.getErrorCode());
        return ResponseUtil.ERROR(HttpServletResponse.SC_BAD_REQUEST, errorResponse);
    }

    @ExceptionHandler(JwtException.class)
    public ResponseEntity<ResponseDto> handleJwtException(JwtException e) {
        ErrorResponseDto errorResponse = new ErrorResponseDto(e.getErrorCode());
        return ResponseUtil.ERROR(HttpServletResponse.SC_BAD_REQUEST, errorResponse);
    }

    @ExceptionHandler(RuntimeException.class)
    public ResponseEntity<ResponseDto> handleException(RuntimeException e) {
        e.printStackTrace();
        ErrorResponseDto errorResponse = new ErrorResponseDto(ErrorCode.SERVER_ERROR);
        return ResponseUtil.ERROR(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, errorResponse, e.getMessage());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ResponseDto> handleException(Exception e) {
        e.printStackTrace();
        ErrorResponseDto errorResponse = new ErrorResponseDto(ErrorCode.SERVER_ERROR);
        return ResponseUtil.ERROR(HttpServletResponse.SC_INTERNAL_SERVER_ERROR, errorResponse, e.getMessage());
    }
}
