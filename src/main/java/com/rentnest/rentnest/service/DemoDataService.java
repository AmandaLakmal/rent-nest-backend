package com.rentnest.rentnest.service;

import java.time.Instant;

/** Adds two demo companies, for showing RentNest. Never called by a controller. */
public interface DemoDataService {
    /**
     * Adds everything or nothing. All dates are counted back from {@code now}.
     *
     * @param password for every demo login
     * @return false when the demo company already exists. Nothing changes then
     */
    boolean load(String password, Instant now);
}
