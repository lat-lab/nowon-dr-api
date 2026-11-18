package com.companywe.communitydr.api.error.exception;

import com.companywe.communitydr.api.error.ErrorCode;
import lombok.Getter;

@Getter
public class UserException extends RuntimeException {
    private final ErrorCode errorCode;

    public UserException(ErrorCode errorCode) {
        super();
        this.errorCode = errorCode;
    }
}
