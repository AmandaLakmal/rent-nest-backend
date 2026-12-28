package com.rentnest.rentnest.config;

import com.rentnest.rentnest.service.OwnerService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/** Creates the account of the system owner at start-up, once, from two private settings. */
@Slf4j
@Component
public class SystemOwnerRunner implements ApplicationRunner {
    private static final int MIN_PASSWORD = 12;

    private final OwnerService ownerService;
    private final String email;
    private final String password;

    public SystemOwnerRunner(OwnerService ownerService, @Value("${rentnest.owner-email:}") String email,
            @Value("${rentnest.owner-password:}") String password) {
        this.ownerService = ownerService;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (email.isBlank() || password.isBlank()) {
            return;
        }
        if (!email.trim().matches("[^@\\s]+@[^@\\s]+") || password.length() < MIN_PASSWORD) {
            log.error("The system owner was not created: SYSTEM_OWNER_EMAIL must be an email, and"
                    + " SYSTEM_OWNER_PASSWORD needs at least {} characters", MIN_PASSWORD);
            return;
        }
        try {
            log.info(ownerService.createOwner(email, password)
                    ? "The system owner was created. Remove SYSTEM_OWNER_PASSWORD from the settings now"
                    : "There is already a system owner, so nothing was changed");
        } catch (RuntimeException e) {
            // The companies must still be able to work.
            log.error("The system owner was not created", e);
        }
    }
}
