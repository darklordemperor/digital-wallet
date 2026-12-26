package com.example.notification.application.port;

/** Real email, which leaves this application. */
public interface OutsideMail {

    void send(String toEmail, String subject, String body);
}
