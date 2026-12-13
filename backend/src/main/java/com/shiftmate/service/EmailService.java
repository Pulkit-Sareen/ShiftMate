package com.shiftmate.service;

import com.shiftmate.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Sends emails in the background. If no SMTP server is configured
 * (MAIL_HOST is empty), the email is just written to the log so the app
 * still works on a laptop without any setup.
 */
@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final String host;
    private final String from;

    public EmailService(ObjectProvider<JavaMailSender> mailSender,
                        @Value("${spring.mail.host:}") String host,
                        AppProperties props) {
        this.mailSender = mailSender;
        this.host = host;
        this.from = props.mailFrom();
    }

    @Async
    public void send(String to, String subject, String text) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (host == null || host.isBlank() || sender == null) {
            log.info("[email not configured] to={} subject=\"{}\" body=\"{}\"", to, subject, text);
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject("ShiftMate: " + subject);
        message.setText(text + "\n\nOpen ShiftMate to see the details.\n\n- The ShiftMate team");
        try {
            sender.send(message);
        } catch (MailException e) {
            log.warn("Could not send email to {}: {}", to, e.getMessage());
        }
    }
}
