package com.rentnest.rentnest.config;

import com.rentnest.rentnest.service.DemoDataService;
import java.time.Clock;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Adds the demo companies at start-up, before the daily job, only when DEMO_PASSWORD is set. */
@Slf4j
@Component
public class DemoDataRunner implements ApplicationRunner {
    private static final int MIN_PASSWORD = 8;

    private final DemoDataService demoDataService;
    private final Clock clock;
    private final String password;

    public DemoDataRunner(DemoDataService demoDataService, Clock clock,
            @Value("${rentnest.demo-password:}") String password) {
        this.demoDataService = demoDataService;
        this.clock = clock;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (password.isBlank()) {
            return;
        }
        if (password.length() < MIN_PASSWORD) {
            log.error("Demo data was not added: DEMO_PASSWORD needs at least {} characters", MIN_PASSWORD);
            return;
        }
        try {
            log.info(demoDataService.load(password, clock.instant()) ? "Demo data was added"
                    : "Demo data is already there, so nothing was changed");
        } catch (RuntimeException e) {
            // The real companies must still be able to work.
            log.error("Demo data was not added", e);
        }
    }
}
