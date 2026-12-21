package com.uet.lms.service;

import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {
    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String smtpUser;

    @Value("${spring.mail.password:}")
    private String smtpPass;

    @Value("${lms.mail-from}")
    private String mailFrom;

    public void send(String to, String subject, String body) {
        if (smtpUser == null || smtpUser.isBlank() || smtpPass == null || smtpPass.isBlank()) {
            log.info("""
                    
                    ===== LMS EMAIL (SMTP not configured) =====
                    To: {}
                    Subject: {}
                    {}
                    ===========================================
                    """, to, subject, body);
            return;
        }
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(mailFrom);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(body, false);
            mailSender.send(message);
        } catch (Exception ex) {
            log.warn("Failed to send email via SMTP, logging body instead: {}", ex.getMessage());
            log.info("Email to {} | {} | {}", to, subject, body);
        }
    }

    public void sendOtp(String to, String otp) {
        send(to, "LMS verification code",
                "Your verification code is " + otp + ". It expires in 15 minutes.");
    }

    public void sendReset(String to, String link) {
        send(to, "LMS password reset",
                "Reset your password using this link (valid for 30 minutes): " + link);
    }

    public void sendReservationReady(String to, String title) {
        send(to, "Reservation ready for pickup",
                "Your reserved book \"" + title + "\" is ready for pickup. Please collect it within 14 days.");
    }

    public void sendDueSoon(String to, String title, String dueDate) {
        send(to, "Book due soon",
                "The book \"" + title + "\" is due on " + dueDate + ". Please return or renew it promptly.");
    }
}
