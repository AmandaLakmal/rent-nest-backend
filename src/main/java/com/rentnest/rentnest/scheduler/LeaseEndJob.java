package com.rentnest.rentnest.scheduler;

import com.rentnest.rentnest.service.LeaseService;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Ends leases after their last day. Also runs at start-up, in case the server was off at midnight. */
@Component
@RequiredArgsConstructor
public class LeaseEndJob {
    private final LeaseService leaseService;

    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "0 5 0 * * *", zone = "Asia/Colombo")
    public void run() {
        leaseService.endFinished();
    }
}
