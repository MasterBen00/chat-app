package com.developer.chatappbackend.email;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

/**
 * SMTP adapter (active when {@code app.email.provider=smtp}). Requires the standard
 * {@code spring.mail.*} configuration (host, port, credentials).
 */
@Service
@ConditionalOnProperty(name = "app.email.provider", havingValue = "smtp")
@RequiredArgsConstructor
public class SmtpEmailService implements EmailService {

    private final JavaMailSender mailSender;

    @Override
    public void sendEmailVerification(String toEmail, String displayName, String verifyUrl) {
        send(toEmail, "Verify your Ember account",
                "Hi " + displayName + ",\n\nConfirm your email:\n" + verifyUrl
                        + "\n\nThis link expires in 24 hours.");
    }

    @Override
    public void sendPasswordReset(String toEmail, String displayName, String resetUrl) {
        send(toEmail, "Reset your Ember password",
                "Hi " + displayName + ",\n\nReset your password:\n" + resetUrl
                        + "\n\nThis link expires in 1 hour. If you didn't request this, ignore it.");
    }

    private void send(String to, String subject, String body) {
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setTo(to);
        msg.setSubject(subject);
        msg.setText(body);
        mailSender.send(msg);
    }
}
