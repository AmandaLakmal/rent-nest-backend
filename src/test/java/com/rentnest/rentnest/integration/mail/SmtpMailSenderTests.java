package com.rentnest.rentnest.integration.mail;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

class SmtpMailSenderTests {
    private final JavaMailSender server = mock(JavaMailSender.class);
    private final SmtpMailSender sender = new SmtpMailSender(server, "rentnest@rentnest.lk");

    @Test
    void demoPeopleNeverGetEmail() {
        sender.send("Tenant@Example.com", "Hello", "Text");
        verify(server, never()).send(any(SimpleMailMessage.class));
    }

    @Test
    void realPeopleDo() {
        sender.send("kasun@notexample.com", "Hello", "Text");
        verify(server).send(any(SimpleMailMessage.class));
    }
}
