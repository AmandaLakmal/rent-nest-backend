package com.rentnest.rentnest.integration.mail;

public interface MailSender {
    void send(String to, String subject, String text);
}
