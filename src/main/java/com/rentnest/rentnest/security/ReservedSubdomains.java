package com.rentnest.rentnest.security;

import java.util.Set;

public final class ReservedSubdomains {
    /** The internal company of the system owner. */
    public static final String SYSTEM = "admin";
    private static final Set<String> NAMES = Set.of("www", "listings", "api", SYSTEM, "app", "mail");

    private ReservedSubdomains() {
    }

    public static boolean contains(String name) {
        return NAMES.contains(name);
    }
}
