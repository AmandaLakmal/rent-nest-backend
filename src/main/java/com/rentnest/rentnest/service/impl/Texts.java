package com.rentnest.rentnest.service.impl;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/** Dates and money as people read them, for messages and emails. */
final class Texts {
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private Texts() {
    }

    static String date(LocalDate day) {
        return DATE.format(day);
    }

    static String month(LocalDate day) {
        return MONTH.format(day);
    }

    /** "Rs. 50,000", with cents only when needed. */
    static String rupees(BigDecimal amount) {
        return String.format(Locale.ENGLISH, "Rs. %,.2f", amount).replaceAll("\\.00$", "");
    }

    static String emptyToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
