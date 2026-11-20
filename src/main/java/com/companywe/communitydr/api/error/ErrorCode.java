package com.companywe.communitydr.api.error;

import com.companywe.communitydr.api.constant.LangCd;
import com.companywe.communitydr.api.domain.ErrorMessageManagement;
import com.companywe.communitydr.api.repository.ErrorMessageManagementRepository;
import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 오류 코드. 코드 번호와 문구는 err_msg_mng 테이블에서 읽어 채운다.
 * (enum 이름 = err_msg_mng.err_nm)
 */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {

    NOT_FOUND_USER,
    DELETED_USER,
    NOT_FOUND_PERMISSION,
    NOT_FOUND_SITE,

    NOT_GRANTED_PERMISSION,

    INVALID_PASSWD,
    INVALID_JWT,
    FORBIDDEN,
    UNAUTHORIZED,

    FAILURE_LOGOUT,
    FAILURE_JWT_VERIFIED,

    JWT_EXPIRED,
    NOT_SUPPORT_JWT,

    // 인증과 회원
    INVALID_PARAMETER,
    HOUSEHOLD_NOT_MATCHED,
    ALREADY_JOINED_HOUSEHOLD,
    DUPLICATED_USER_ID,
    REQUIRED_TERMS_NOT_AGREED,
    INVALID_CURRENT_PASSWD,
    NOT_FOUND_HOUSEHOLD,
    NOT_FOUND_TERMS,
    KAKAO_NOT_READY,
    KAKAO_SIGNUP_EXPIRED,

    // 절전 캠페인
    NOT_FOUND_EVENT,
    INVALID_EVENT_TIME,
    EVENT_NOT_WEEKDAY,
    EVENT_OVERLAPPED,
    CBL_NOT_AVAILABLE,
    EVENT_NOT_CANCELABLE,
    EVENT_NOT_JOINABLE,
    ALREADY_PARTICIPATED,
    NOT_PARTICIPATED,
    EVENT_NOT_RUNNING,
    NOT_FOUND_GUIDE,

    // 공지사항
    NOT_FOUND_NOTICE,
    // 운영자 화면
    NOT_FOUND_CREDIT,
    CREDIT_NOT_PAYABLE,

    SERVER_ERROR;

    private String code;
    private String ko;
    private String en;

    @Slf4j
    @Component
    @Transactional(readOnly = true)
    @RequiredArgsConstructor
    public static class ErrorMessageInjector {
        private final ErrorMessageManagementRepository errorMessageManagementRepository;

        @PostConstruct
        public void setErrorMessage() {
            for (ErrorCode errorCode : ErrorCode.values()) {
                try {
                    List<ErrorMessageManagement> errorList = errorMessageManagementRepository.findAllByName(errorCode.name());
                    ErrorMessageManagement koErrInfo = errorList.stream()
                            .filter(error -> error.getLang().equals(LangCd.KO.getValue())).findAny().orElse(null);
                    ErrorMessageManagement enErrInfo = errorList.stream()
                            .filter(error -> error.getLang().equals(LangCd.EN.getValue())).findAny().orElse(null);

                    errorCode.code = koErrInfo.getCode();
                    errorCode.ko = koErrInfo.getMessage();
                    errorCode.en = enErrInfo.getMessage();
                } catch (Exception e) {
                    log.error("[error-code] {} 의 문구가 err_msg_mng 에 없습니다.", errorCode.name());
                }
            }
        }
    }
}
