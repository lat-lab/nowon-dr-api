package com.companywe.communitydr.api.error.exception;

import com.companywe.communitydr.api.error.ErrorCode;
import lombok.Getter;

@Getter
public class EventException extends RuntimeException {
    private final ErrorCode errorCode;

    public EventException(ErrorCode errorCode) {
        super();
        this.errorCode = errorCode;
    }
}
