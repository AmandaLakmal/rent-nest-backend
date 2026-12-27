package com.rentnest.rentnest.config;

import java.time.Clock;
import java.time.ZoneId;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

@Configuration
@EnableAsync
@EnableScheduling
@EnableConfigurationProperties({AppProperties.class, PayHereProperties.class, AiProperties.class})
public class AppConfig {
    public static final ZoneId SRI_LANKA = ZoneId.of("Asia/Colombo");

    AppConfig(AppProperties properties, Environment environment) {
        if (environment.acceptsProfiles(Profiles.of("prod")) && !properties.hasDomain()) {
            throw new IllegalStateException("APP_DOMAIN must be set in production");
        }
    }

    /** Use this clock for "today", so business dates are always Sri Lankan dates. */
    @Bean
    Clock clock() {
        return Clock.system(SRI_LANKA);
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
