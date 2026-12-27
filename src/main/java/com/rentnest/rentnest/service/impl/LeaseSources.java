package com.rentnest.rentnest.service.impl;

import com.rentnest.rentnest.entity.Lease;
import com.rentnest.rentnest.entity.LeaseClause;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The numbered parts of one lease that the AI may read, and the checks on what it quotes. */
final class LeaseSources {
    private static final Pattern MONEY = Pattern.compile("(?i)(?:rs\\.?|lkr|rupees)\\s*([\\d,]+(?:\\.\\d+)?)"
            + "|([\\d,]*\\d(?:\\.\\d+)?)\\s*(?:rupees|lkr)");

    /** @param name what the tenant sees, such as "Clause 3" */
    record Source(String id, String name, String text) {
    }

    private final Map<String, Source> sources = new LinkedHashMap<>();

    LeaseSources(Lease lease, List<LeaseClause> clauses) {
        term("First day of the lease: " + Texts.date(lease.getStartDate()));
        term("Last day of the lease: " + Texts.date(lease.getEndDate()));
        term("Monthly rent: " + Texts.rupees(lease.getRent()));
        term("Rent is due on day " + lease.getDueDay() + " of each month");
        term("Deposit: " + Texts.rupees(lease.getDeposit()));
        term(lease.getLateFee().signum() == 0 ? "Late fee: none"
                : "Late fee: %s for each bill, added when it is still unpaid %d days after the due date"
                        .formatted(Texts.rupees(lease.getLateFee()), lease.getLateGraceDays() + 1));
        term("Number of people who live there: " + lease.getOccupants());
        clauses.forEach(c -> add("clause-" + c.getClauseNumber(), "Clause " + c.getClauseNumber(), c.getText()));
    }

    private void term(String text) {
        add("term-" + (sources.size() + 1), "Lease terms", text);
    }

    private void add(String id, String name, String text) {
        sources.put(id, new Source(id, name, text));
    }

    /** What is sent to the AI. */
    Map<String, String> texts() {
        Map<String, String> texts = new LinkedHashMap<>();
        sources.values().forEach(s -> texts.put(s.id(), s.text()));
        return texts;
    }

    /** The part of the lease that really has these words, or empty. */
    Optional<Source> find(String id, String quote) {
        String words = simple(quote);
        return Optional.ofNullable(id).map(i -> sources.get(i.trim().toLowerCase(Locale.ROOT)))
                .filter(s -> words.length() >= 3 && simple(s.text()).contains(words));
    }

    /** True when every money amount in the answer is written in the lease. The AI must never work one out. */
    boolean hasOnlyKnownAmounts(String answer) {
        Set<BigDecimal> known = sources.values().stream().flatMap(s -> numbers(s.text())).collect(Collectors.toSet());
        return MONEY.matcher(answer).results().map(m -> m.group(1) == null ? m.group(2) : m.group(1))
                .flatMap(LeaseSources::numbers).allMatch(known::contains);
    }

    private static Stream<BigDecimal> numbers(String text) {
        return Pattern.compile("\\d[\\d,]*(?:\\.\\d+)?").matcher(text).results()
                .map(m -> new BigDecimal(m.group().replace(",", "")).stripTrailingZeros());
    }

    /** Ignores spaces, capital letters and the shape of quote marks. */
    private static String simple(String text) {
        return text == null ? "" : text.replaceAll("[\u2018\u2019]", "'").replaceAll("[\u201c\u201d]", "\"")
                .replaceAll("\\s+", " ").trim().toLowerCase(Locale.ROOT);
    }
}
