package com.developer.chatappbackend.exception;

import org.springframework.http.HttpStatus;

/** Concrete {@link ApiException} subtypes with preset status + code. */
public final class Exceptions {

    private Exceptions() {
    }

    public static class NotFoundException extends ApiException {
        public NotFoundException(String message) {
            super(HttpStatus.NOT_FOUND, ErrorCode.NOT_FOUND, message);
        }
    }

    public static class BadRequestException extends ApiException {
        public BadRequestException(String message) {
            super(HttpStatus.BAD_REQUEST, ErrorCode.VALIDATION_ERROR, message);
        }
    }

    public static class ConflictException extends ApiException {
        public ConflictException(String message) {
            super(HttpStatus.CONFLICT, ErrorCode.CONFLICT, message);
        }
    }

    public static class UnauthorizedException extends ApiException {
        public UnauthorizedException(ErrorCode code, String message) {
            super(HttpStatus.UNAUTHORIZED, code, message);
        }
    }

    public static class ForbiddenException extends ApiException {
        public ForbiddenException(ErrorCode code, String message) {
            super(HttpStatus.FORBIDDEN, code, message);
        }
    }

    public static class RateLimitException extends ApiException {
        public RateLimitException(String message) {
            super(HttpStatus.TOO_MANY_REQUESTS, ErrorCode.RATE_LIMITED, message);
        }
    }
}
