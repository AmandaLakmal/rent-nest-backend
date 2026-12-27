package com.rentnest.rentnest.scheduler;

import com.rentnest.rentnest.service.BillingService;
import com.rentnest.rentnest.service.LeaseService;
import com.rentnest.rentnest.service.NotificationService;
import java.time.Clock;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Everything that happens once a day, in this order: a lease is billed for its last month before it ends. Also runs at
 * start-up, in case the server was off at midnight. Every step is safe to run twice.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DailyJob {
    private final BillingService billingService;
    private final LeaseService leaseService;
    private final NotificationService notificationService;
    private final Clock clock;

    @EventListener(ApplicationReadyEvent.class)
    @Scheduled(cron = "0 5 0 * * *", zone = "Asia/Colombo")
    public void run() {
        LocalDate today = LocalDate.now(clock);
        step("create invoices", () -> billingService.createInvoices(today));
        step("add late fees", () -> billingService.addLateFees(today));
        step("end leases", leaseService::endFinished);
        step("plan reminders", () -> notificationService.planReminders(today));
    }

    private static void step(String name, Runnable work) {
        try {
            work.run();
        } catch (RuntimeException e) {
            log.error("Daily job failed to {}", name, e);
        }
    }
}
