package com.rentnest.rentnest.integration.mail;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Development only: shows the email in the log, so no mail account is needed. */
@Slf4j
@Component
@ConditionalOnProperty(name = "rentnest.log-emails", havingValue = "true")
public class LogMailSender implements MailSender {
    @Override
    public void send(String to, String subject, String text) {
        log.info("\n--- EMAIL (not sent) ---\nTo: {}\nSubject: {}\n\n{}\n------------------------", to, subject, text);
    }
}
