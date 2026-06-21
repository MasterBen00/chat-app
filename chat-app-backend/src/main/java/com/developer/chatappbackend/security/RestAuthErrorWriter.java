package com.developer.chatappbackend.security;

import com.developer.chatappbackend.exception.ErrorCode;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;

/**
 * Renders 401/403 from the security filter chain using the same error envelope as
 * the rest of the API. The payload here is composed of fixed, server-controlled
 * strings (plus the request URI), so it is serialised directly without Jackson —
 * avoiding a hard dependency on the JSON layer inside the security filters.
 */
@Component
public class RestAuthErrorWriter implements AuthenticationEntryPoint, AccessDeniedHandler {

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        write(request, response, 401, "Unauthorized", ErrorCode.UNAUTHORIZED, "Authentication is required.");
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response,
                       AccessDeniedException accessDeniedException) throws IOException {
        write(request, response, 403, "Forbidden", ErrorCode.FORBIDDEN, "Access is denied.");
    }

    private void write(HttpServletRequest request, HttpServletResponse response,
                       int status, String error, ErrorCode code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding("UTF-8");

        String json = """
                {"timestamp":"%s","status":%d,"error":"%s","code":"%s","message":"%s","path":"%s","fieldErrors":[]}"""
                .formatted(Instant.now(), status, error, code.name(), message, escape(request.getRequestURI()));
        response.getWriter().write(json);
    }

    private String escape(String value) {
        return value == null ? "" : value.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
