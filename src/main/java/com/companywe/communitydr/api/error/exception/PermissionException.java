package com.companywe.communitydr.api.error.exception;

import com.companywe.communitydr.api.error.ErrorCode;
import lombok.Getter;

@Getter
public class PermissionException extends RuntimeException {
    private final ErrorCode errorCode;

    public PermissionException(ErrorCode errorCode) {
        super();
        this.errorCode = errorCode;
    }
}
