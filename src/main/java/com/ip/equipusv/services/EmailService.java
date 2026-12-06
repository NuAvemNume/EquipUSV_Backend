package com.ip.equipusv.services;

import com.ip.equipusv.config.NotificationMailProperties;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/**
 * Sends plain-text e-mails. When no SMTP server is configured (no {@code spring.mail.host}),
 * the message is written to the log instead so local development and tests keep working.
 */
@Slf4j
@Service
public class EmailService {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final NotificationMailProperties mailProperties;

    public EmailService(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            NotificationMailProperties mailProperties
    ) {
        this.mailSenderProvider = mailSenderProvider;
        this.mailProperties = mailProperties;
    }

    /** Returns true when the message was handed to the SMTP server. */
    public boolean send(String to, String subject, String body) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();

        if (mailSender == null) {
            log.info("SMTP is not configured; e-mail not sent.\nTo: {}\nSubject: {}\n\n{}", to, subject, body);
            return false;
        }

        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, "UTF-8");
            helper.setFrom(mailProperties.from());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(body, false);
            mailSender.send(message);
            return true;
        } catch (MessagingException | MailException exception) {
            log.error("Failed to send e-mail \"{}\" to {}", subject, to, exception);
            return false;
        }
    }
}
