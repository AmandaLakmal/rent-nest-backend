package com.rentnest.rentnest;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

class ReportTests extends ApiTest {
    private static final ZoneId SRI_LANKA = ZoneId.of("Asia/Colombo");
    private static final String INCOME = "/api/reports/income";
    private static final String SUMMARY = "/api/reports/summary";

    private final LocalDate today = LocalDate.now(SRI_LANKA);
    private final LocalDate month = today.withDayOfMonth(1);
    private MockHttpSession admin;
    private long company;
    private long property;
    private long unit;
    private long lease;

    @BeforeEach
    void company() throws Exception {
        admin = signUp("alpha");
        createUser(admin, "t@alpha.lk", "TENANT");
        mail.next();
        company = jdbc.queryForObject("select id from companies", Long.class);
        property = createProperty(admin, userId("admin@alpha.lk"));
        unit = createUnit(admin, property, "50000", "AVAILABLE");
        lease = rentOut(admin, unit, userId("t@alpha.lk"), month.minusMonths(1), today.plusYears(1), 2);
        // The tests write their own bills.
        jdbc.update("delete from invoice_lines");
        jdbc.update("delete from invoices");
    }

    @Test
    void anotherCompanySeesNothing() throws Exception {
        pay(bill(month, today, "50000"), "50000", today, "CONFIRMED");
        MockHttpSession b = signUp("beta");
        getAs(b, INCOME).andExpect(status().isOk()).andExpect(jsonPath("$.income").value(0))
                .andExpect(jsonPath("$.properties", hasSize(0)));
        getAs(b, INCOME + "?propertyId=" + property).andExpect(status().isNotFound());
        getAs(b, SUMMARY).andExpect(jsonPath("$.bills").value(0));
        MockHttpSession tenant = join(admin, "t2@alpha.lk", "TENANT");
        for (String path : List.of(INCOME, SUMMARY)) {
            getAs(tenant, path).andExpect(status().isForbidden());
        }
        // A landlord without a property sees no money of the company.
        MockHttpSession landlord = join(admin, "l@alpha.lk", "LANDLORD");
        getAs(landlord, INCOME).andExpect(jsonPath("$.income").value(0));
        getAs(landlord, SUMMARY).andExpect(jsonPath("$.bills").value(0));
        getAs(admin, INCOME).andExpect(jsonPath("$.income").value(50000));
    }

    @Test
    void theFourPartsOfThisMonthAddUp() throws Exception {
        long bill = bill(month, today.minusDays(1), "50000");
        pay(bill, "30000", today, "CONFIRMED");
        pay(bill, "5000", today, "PENDING");
        pay(bill, "999", today, "REJECTED");
        getAs(admin, SUMMARY).andExpect(jsonPath("$.billed").value(50000)).andExpect(jsonPath("$.paid").value(30000))
                .andExpect(jsonPath("$.waiting").value(5000)).andExpect(jsonPath("$.late").value(15000))
                .andExpect(jsonPath("$.toCome").value(0)).andExpect(jsonPath("$.openBills").value(1))
                .andExpect(jsonPath("$.open[0].balance").value(20000));
        jdbc.update("update invoices set due_date = ?", today);
        getAs(admin, SUMMARY).andExpect(jsonPath("$.late").value(0)).andExpect(jsonPath("$.toCome").value(15000));
    }

    @Test
    void incomeCountsOnTheDayItWasPaid() throws Exception {
        long old = bill(month.minusMonths(1), month.minusDays(20), "50000");
        pay(old, "20000", month.minusDays(1), "CONFIRMED");
        pay(old, "10000", month, "CONFIRMED");
        pay(old, "7000", month, "PENDING");

        getAs(admin, INCOME).andExpect(jsonPath("$.income").value(30000)).andExpect(jsonPath("$.months", hasSize(6)))
                .andExpect(jsonPath("$.months[4].income").value(20000))
                .andExpect(jsonPath("$.months[5].income").value(10000))
                .andExpect(jsonPath("$.months[0].income").value(0))
                .andExpect(jsonPath("$.unpaid").value(20000)).andExpect(jsonPath("$.late").value(20000))
                .andExpect(jsonPath("$.units").value(1)).andExpect(jsonPath("$.emptyUnits").value(0));
        getAs(admin, INCOME + "?from=" + month + "&to=" + today + "&propertyId=" + property)
                .andExpect(jsonPath("$.income").value(10000)).andExpect(jsonPath("$.months", hasSize(1)))
                .andExpect(jsonPath("$.properties[0].income").value(10000));
        long other = createProperty(admin, userId("admin@alpha.lk"));
        createUnit(admin, other, "1", "UNLISTED");
        getAs(admin, INCOME + "?propertyId=" + other).andExpect(jsonPath("$.income").value(0))
                .andExpect(jsonPath("$.unpaid").value(0)).andExpect(jsonPath("$.emptyUnits").value(1));
    }

    @Test
    void repairCostsUseTheSriLankanDayOfTheFix() throws Exception {
        long admins = userId("admin@alpha.lk");
        jdbc.update("insert into maintenance_requests (company_id, unit_id, reported_by, title, category, urgency, status,"
                + " cost, created_at) values (?, ?, ?, 'Tap', 'PLUMBING', 'LOW', 'CLOSED', 2500, now(6))", company, unit, admins);
        long repair = jdbc.queryForObject("select id from maintenance_requests", Long.class);
        // Half past midnight on the 1st in Sri Lanka is still the day before in UTC.
        Instant fixed = month.atTime(LocalTime.of(0, 30)).atZone(SRI_LANKA).toInstant();
        jdbc.update("insert into maintenance_history (company_id, request_id, old_status, new_status, changed_by, created_at)"
                + " values (?, ?, 'IN_PROGRESS', 'FIXED', ?, ?)", company, repair, admins,
                fixed.atZone(ZoneId.of("UTC")).toLocalDateTime());
        getAs(admin, INCOME + "?from=" + month + "&to=" + today).andExpect(jsonPath("$.repairCosts").value(2500));
        getAs(admin, INCOME + "?from=" + month.minusMonths(1) + "&to=" + month.minusDays(1))
                .andExpect(jsonPath("$.repairCosts").value(0));
    }

    @Test
    void wrongDatesAreRefused() throws Exception {
        getAs(admin, INCOME + "?from=2026-05-02&to=2026-05-01").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.to").exists());
        getAs(admin, INCOME + "?from=2020-01-01&to=2026-05-01").andExpect(jsonPath("$.fields.from").exists());
        getAs(admin, INCOME + "?from=2023-01-15&to=2025-12-31").andExpect(status().isOk())
                .andExpect(jsonPath("$.months", hasSize(36)));
        getAs(admin, INCOME + "?from=x").andExpect(status().isBadRequest());
    }

    @Test
    void aTenantWhoPaysLaterEachMonthIsFlagged() throws Exception {
        long newest = paidLate(1, 6);
        paidLate(2, 3);
        getAs(admin, SUMMARY).andExpect(jsonPath("$.warnings", hasSize(0)));
        paidLate(3, 1);
        getAs(admin, SUMMARY).andExpect(jsonPath("$.warnings", hasSize(1)))
                .andExpect(jsonPath("$.warnings[0].daysLate[0]").value(1))
                .andExpect(jsonPath("$.warnings[0].daysLate[2]").value(6))
                .andExpect(jsonPath("$.warnings[0].leaseId").value(lease));
        jdbc.update("update payments set paid_on = date_sub(paid_on, interval 3 day) where invoice_id = ?", newest);
        getAs(admin, SUMMARY).andExpect(jsonPath("$.warnings", hasSize(0)));
    }

    @Test
    void aTenantWhoIsOnlyLessEarlyIsNotFlagged() throws Exception {
        paidLate(1, 0);
        paidLate(2, -2);
        paidLate(3, -4);
        getAs(admin, SUMMARY).andExpect(jsonPath("$.warnings", hasSize(0)));
    }

    @Test
    void reactPagesOpenDirectlyButUnknownFilesAndApisDoNot() throws Exception {
        for (String page : List.of("/landlord/leases/7", "/login", "/worker")) {
            mvc.perform(get(page)).andExpect(status().isOk())
                    .andExpect(content().string(org.hamcrest.Matchers.containsString("RentNest app")));
        }
        mvc.perform(get("/assets/old.js")).andExpect(status().isNotFound());
        mvc.perform(get("/favicon.xyz")).andExpect(status().isNotFound());
        getAs(admin, "/api/nothing").andExpect(status().isNotFound()).andExpect(jsonPath("$.message").value("Not found"));
    }

    private long paidLate(int monthsAgo, int days) {
        LocalDate due = month.minusMonths(monthsAgo).plusDays(4);
        long bill = bill(month.minusMonths(monthsAgo), due, "50000");
        pay(bill, "20000", due.minusDays(9), "CONFIRMED");
        pay(bill, "30000", due.plusDays(days), "CONFIRMED");
        jdbc.update("update invoices set status = 'PAID' where id = ?", bill);
        return bill;
    }

    private long bill(LocalDate period, LocalDate due, String amount) {
        jdbc.update("insert into invoices (company_id, lease_id, period, due_date, status, created_at)"
                + " values (?, ?, ?, ?, 'UNPAID', now(6))", company, lease, period, due);
        long id = jdbc.queryForObject("select max(id) from invoices", Long.class);
        jdbc.update("insert into invoice_lines (company_id, invoice_id, type, description, amount, created_at)"
                + " values (?, ?, 'RENT', 'Rent', ?, now(6))", company, id, amount);
        return id;
    }

    private void pay(long bill, String amount, LocalDate day, String status) {
        jdbc.update("insert into payments (company_id, invoice_id, amount, method, status, paid_on, created_at)"
                + " values (?, ?, ?, 'SLIP', ?, ?, now(6))", company, bill, amount, status, day);
    }
}
