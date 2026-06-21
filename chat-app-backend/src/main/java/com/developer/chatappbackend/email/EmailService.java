package com.developer.chatappbackend.email;

/**
 * Transactional email port. Default impl logs (dev); an SMTP adapter sends real
 * mail when {@code app.email.provider=smtp}. Templates are intentionally simple.
 */
public interface EmailService {

    void sendEmailVerification(String toEmail, String displayName, String verifyUrl);

    void sendPasswordReset(String toEmail, String displayName, String resetUrl);
}
