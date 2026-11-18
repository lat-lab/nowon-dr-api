package com.companywe.communitydr.api.error.exception;

import com.companywe.communitydr.api.error.ErrorCode;
import lombok.Getter;

@Getter
public class CommonException extends RuntimeException {
    private final ErrorCode errorCode;

    public CommonException(ErrorCode errorCode) {
        super();
        this.errorCode = errorCode;
    }
}
