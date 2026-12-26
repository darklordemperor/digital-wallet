package com.example.notification.adapter.out.mail;

import com.example.notification.application.port.OutsideMail;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Over SMTP. Locally that is Mailpit, which delivers nothing and shows every email at http://localhost:8025. */
@Component
class SmtpMail implements OutsideMail {

    private final JavaMailSender mailSender;
    private final String from;

    SmtpMail(JavaMailSender mailSender, @Value("${notification.mail-from}") String from) {
        this.mailSender = mailSender;
        this.from = from;
    }

    @Override
    public void send(String toEmail, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(toEmail);
        message.setSubject(subject);
        message.setText(body);
        mailSender.send(message);
    }
}
