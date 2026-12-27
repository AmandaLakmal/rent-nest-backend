package com.rentnest.rentnest.integration.mail;

import com.rentnest.rentnest.config.AppProperties;
import com.rentnest.rentnest.entity.enums.TokenType;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/** Sends invite and reset links after the database change is saved, without making the user wait. */
@Slf4j
@Component
@RequiredArgsConstructor
public class AccountLinkMailer {
    private final MailSender mailSender;
    private final AppProperties properties;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void send(AccountLinkCreated event) {
        boolean invite = event.type() == TokenType.INVITE;
        // After '#', so the token is not sent to servers or saved in their logs.
        String link = properties.siteUrl() + (invite ? "/accept-invite" : "/reset-password") + "#token=" + event.token();
        String subject = invite ? "Your RentNest account for " + event.companyName() : "Choose a new RentNest password";
        String text = invite
                ? "Hello %s,%n%n%s has created a RentNest account for you. Open this link to choose your password:%n%n%s%n%nThe link works once, for 7 days."
                : "Hello %s,%n%nOpen this link to choose a new password for your %s account:%n%n%s%n%nThe link works once, for 1 hour. If you did not ask for this, ignore this email.";
        try {
            mailSender.send(event.email(), subject, text.formatted(event.fullName(), event.companyName(), link));
        } catch (RuntimeException e) {
            log.error("Could not send a {} email", event.type(), e);
        }
    }
}
