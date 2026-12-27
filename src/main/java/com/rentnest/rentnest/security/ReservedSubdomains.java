package com.rentnest.rentnest.security;

import java.util.Set;

public final class ReservedSubdomains {
    private static final Set<String> NAMES = Set.of("www", "listings", "api", "admin", "app", "mail");

    private ReservedSubdomains() {
    }

    public static boolean contains(String name) {
        return NAMES.contains(name);
    }
}
