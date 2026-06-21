package com.developer.chatappbackend.exception;

/**
 * Stable, machine-readable error codes returned to clients in the error
 * envelope. The frontend switches on these; human-facing copy lives in
 * {@code message}. Adding a code is backwards-compatible; never repurpose one.
 */
public enum ErrorCode {
    VALIDATION_ERROR,
    INVALID_CREDENTIALS,
    INVALID_TOKEN,
    UNAUTHORIZED,
    FORBIDDEN,
    NOT_FOUND,
    CONFLICT,
    CONVERSATION_ACCESS_DENIED,
    USER_BLOCKED,
    RATE_LIMITED,
    INTERNAL_ERROR
}
