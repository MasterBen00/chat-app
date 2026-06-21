package com.developer.chatappbackend.email;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

/** Default email adapter — logs the link so flows are testable without an SMTP server. */
@Slf4j
@Service
@ConditionalOnProperty(name = "app.email.provider", havingValue = "log", matchIfMissing = true)
public class LogEmailService implements EmailService {

    @Override
    public void sendEmailVerification(String toEmail, String displayName, String verifyUrl) {
        log.info("[email:log] verify {} -> {}", toEmail, verifyUrl);
    }

    @Override
    public void sendPasswordReset(String toEmail, String displayName, String resetUrl) {
        log.info("[email:log] password-reset {} -> {}", toEmail, resetUrl);
    }
}
