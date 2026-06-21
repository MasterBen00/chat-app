package com.developer.chatappbackend.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/**
 * Base type for all domain/application errors. Carries the HTTP status and a
 * stable {@link ErrorCode} so the global handler can translate any thrown
 * subtype into the standard error envelope without per-type wiring.
 */
@Getter
public class ApiException extends RuntimeException {

    private final transient HttpStatus status;
    private final ErrorCode code;

    public ApiException(HttpStatus status, ErrorCode code, String message) {
        super(message);
        this.status = status;
        this.code = code;
    }
}
