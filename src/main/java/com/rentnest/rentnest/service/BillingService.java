package com.rentnest.rentnest.service;

import com.rentnest.rentnest.entity.Lease;
import java.time.LocalDate;

/** Makes and changes invoices. Used by jobs and by other services, never by a controller. */
public interface BillingService {
    /** Creates the missing invoices of one lease. Call it with the unit locked. */
    void bill(Lease lease, LocalDate today);

    /** Works out the rent again after the last day of a lease moved. Call it with the unit locked. */
    void adjust(Lease lease, LocalDate lastDay);

    /** Puts waiting utility shares on a bill of the tenant. Call it with the unit locked. */
    void addShares(Lease lease, LocalDate today);

    /** Creates every missing invoice. Running it twice is safe. */
    void createInvoices(LocalDate today);

    /** Adds late fees to overdue invoices. Running it twice is safe. */
    void addLateFees(LocalDate today);
}
