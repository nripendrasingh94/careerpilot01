package com.careeragent.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

@Getter
public class CareerAgentException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;

    public CareerAgentException(String message, HttpStatus status, String errorCode) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    public CareerAgentException(String message, HttpStatus status) {
        this(message, status, "GENERIC_ERROR");
    }
}
