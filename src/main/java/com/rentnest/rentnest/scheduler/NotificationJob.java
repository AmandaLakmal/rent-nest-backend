package com.rentnest.rentnest.scheduler;

import com.rentnest.rentnest.service.NotificationService;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Sends waiting emails about once a minute. Tests turn it off and send by themselves. */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "rentnest.send-notifications", havingValue = "true", matchIfMissing = true)
public class NotificationJob {
    private final NotificationService notificationService;
    private final Clock clock;

    @Scheduled(initialDelayString = "PT20S", fixedDelayString = "PT1M")
    public void run() {
        notificationService.sendDue(clock.instant());
    }
}
