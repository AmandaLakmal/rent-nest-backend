package com.rentnest.rentnest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.rentnest.rentnest.config.SystemOwnerRunner;
import com.rentnest.rentnest.service.BillingService;
import com.rentnest.rentnest.service.LeaseService;
import com.rentnest.rentnest.service.NotificationService;
import com.rentnest.rentnest.service.OwnerService;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;

class SystemOwnerTests extends ApiTest {
    private static final String EMAIL = "owner@rentnest.lk";
    private static final String COMPANIES = "/api/owner/companies";

    @Autowired OwnerService owners;
    @Autowired BillingService billing;
    @Autowired LeaseService leases;
    @Autowired NotificationService notifications;

    private MockHttpSession owner() throws Exception {
        assertThat(owners.createOwner(EMAIL, PASSWORD)).isTrue();
        return login(EMAIL, PASSWORD);
    }

    private long companyId(String subdomain) {
        return jdbc.queryForObject("select id from companies where subdomain = ?", Long.class, subdomain);
    }

    private void turn(MockHttpSession owner, String subdomain, boolean on) throws Exception {
        putAs(owner, COMPANIES + "/" + companyId(subdomain) + "/access", "{\"on\":" + on + "}")
                .andExpect(status().isNoContent());
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    @Test
    void theAccountIsCreatedOnceFromGoodSettings() throws Exception {
        new SystemOwnerRunner(owners, "", "").run(null);
        new SystemOwnerRunner(owners, EMAIL, "").run(null);
        new SystemOwnerRunner(owners, EMAIL, "too short").run(null);
        new SystemOwnerRunner(owners, "not an email", PASSWORD).run(null);
        assertThat(count("users")).isZero();

        new SystemOwnerRunner(owners, " Owner@RentNest.lk ", PASSWORD).run(null);
        new SystemOwnerRunner(owners, "other@rentnest.lk", "another password").run(null);
        assertThat(count("users")).isEqualTo(1);
        getAs(login(EMAIL, PASSWORD), "/api/auth/me").andExpect(jsonPath("$.role").value("SYSTEM_OWNER"));
    }

    @Test
    void aUserOfACompanyNeverBecomesTheOwner() throws Exception {
        MockHttpSession admin = signUp("alpha");
        assertThatThrownBy(() -> owners.createOwner("admin@alpha.lk", PASSWORD))
                .isInstanceOf(IllegalStateException.class);
        // The runner must not stop the application.
        new SystemOwnerRunner(owners, "admin@alpha.lk", PASSWORD).run(null);

        postAs(admin, "/api/users", "{\"fullName\":\"X\",\"email\":\"x@alpha.lk\",\"role\":\"SYSTEM_OWNER\",\"sendBy\":\"EMAIL\"}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.role").exists());
        long worker = createUser(admin, "w@alpha.lk", "WORKER");
        putAs(admin, "/api/users/" + worker, "{\"fullName\":\"W\",\"role\":\"SYSTEM_OWNER\",\"active\":true}")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.role").exists());
        assertThat(jdbc.queryForObject("select count(*) from users where role = 'SYSTEM_OWNER'", Integer.class)).isZero();
        // The address of the internal company cannot be taken.
        postAs(null, "/api/public/companies", """
                {"companyName":"X","subdomain":"admin","fullName":"X","email":"x@x.lk","password":"correct horse"}""")
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.subdomain").exists());
    }

    @Test
    void onlyTheOwnerCanUseTheOwnerPages() throws Exception {
        MockHttpSession admin = signUp("alpha");
        String access = COMPANIES + "/" + companyId("alpha") + "/access";
        for (MockHttpSession session : new MockHttpSession[] {admin, join(admin, "l@alpha.lk", "LANDLORD"),
                join(admin, "t@alpha.lk", "TENANT"), join(admin, "w@alpha.lk", "WORKER"),
                join(admin, "m@alpha.lk", "PROPERTY_MANAGER")}) {
            getAs(session, "/api/owner/summary").andExpect(status().isForbidden());
            getAs(session, COMPANIES).andExpect(status().isForbidden());
            putAs(session, access, "{\"on\":false}").andExpect(status().isForbidden());
        }
        getAs(null, COMPANIES).andExpect(status().isUnauthorized());
        getAs(admin, "/api/auth/me").andExpect(status().isOk());
    }

    @Test
    void theOwnerSeesCountsButNothingInsideACompany() throws Exception {
        MockHttpSession admin = signUp("alpha");
        signUp("beta");
        long property = createProperty(admin, userId("admin@alpha.lk"));
        long unit = createUnit(admin, property, "45000", "AVAILABLE");
        createUnit(admin, property, "45000", "UNLISTED");
        deleteAs(admin, "/api/units/" + createUnit(admin, property, "45000", "AVAILABLE"));
        MockHttpSession owner = owner();

        String body = getAs(owner, COMPANIES).andExpect(status().isOk()).andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].subdomain").value("beta"))
                .andExpect(jsonPath("$.items[1].name").value("Company alpha"))
                .andExpect(jsonPath("$.items[1].users").value(1))
                .andExpect(jsonPath("$.items[1].units").value(2))
                .andExpect(jsonPath("$.items[1].available").value(1))
                .andExpect(jsonPath("$.items[1].switchedOffAt").isEmpty())
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain("@", "Lake House", "Secret Lane", "45000");
        getAs(owner, COMPANIES + "?size=1&page=1").andExpect(jsonPath("$.items[0].subdomain").value("alpha"))
                .andExpect(jsonPath("$.totalItems").value(2));
        getAs(owner, "/api/owner/summary").andExpect(jsonPath("$.companies").value(2))
                .andExpect(jsonPath("$.switchedOff").value(0)).andExpect(jsonPath("$.units").value(2))
                .andExpect(jsonPath("$.publicHomes").value(1));

        for (String path : new String[] {"/api/properties", "/api/properties/" + property, "/api/units/" + unit,
                "/api/users", "/api/leases", "/api/payments", "/api/invoices", "/api/maintenance", "/api/enquiries",
                "/api/audit-logs", "/api/reports/income", "/api/utility-bills", "/api/files/1"}) {
            getAs(owner, path).andExpect(status().isForbidden());
        }
    }

    @Test
    void aCompanyThatIsOffIsClosedEverywhereAndNothingIsLost() throws Exception {
        MockHttpSession admin = signUp("alpha");
        MockHttpSession other = signUp("beta");
        MockHttpSession tenant = join(admin, "t@alpha.lk", "TENANT");
        long unit = createUnit(admin, createProperty(admin, userId("admin@alpha.lk")), "45000", "AVAILABLE");
        createUser(admin, "w@alpha.lk", "WORKER");
        String invite = mail.next().token();
        postAs(null, "/api/auth/forgot-password", "{\"email\":\"t@alpha.lk\"}");
        String reset = mail.next().token();
        MockHttpSession owner = owner();

        turn(owner, "alpha", false);
        turn(owner, "alpha", false);
        getAs(admin, "/api/properties").andExpect(status().isUnauthorized());
        getAs(tenant, "/api/auth/me").andExpect(status().isUnauthorized());
        postAs(null, "/api/auth/login", loginJson("admin@alpha.lk", PASSWORD)).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value(containsString("switched off")));
        // Somebody who only guesses learns nothing about the company.
        postAs(null, "/api/auth/login", loginJson("admin@alpha.lk", "wrong password"))
                .andExpect(jsonPath("$.message").value(containsString("not correct")));
        postAs(null, "/api/auth/accept-invite", tokenJson(invite, PASSWORD)).andExpect(status().is4xxClientError());
        postAs(null, "/api/auth/reset-password", tokenJson(reset, PASSWORD)).andExpect(status().is4xxClientError());
        postAs(null, "/api/auth/forgot-password", "{\"email\":\"admin@alpha.lk\"}").andExpect(status().isNoContent());
        assertThat(mail.sent).isEmpty();

        getAs(null, "/api/public/listings").andExpect(jsonPath("$.items", hasSize(0)));
        getAs(null, "/api/public/listings/areas").andExpect(jsonPath("$", hasSize(0)));
        getAs(null, "/api/public/listings/" + unit).andExpect(status().isNotFound());
        postAs(null, "/api/public/listings/" + unit + "/enquiries",
                "{\"name\":\"V\",\"phone\":\"0771234567\",\"message\":\"Hi\"}").andExpect(status().isNotFound());
        getAs(owner, "/api/owner/summary").andExpect(jsonPath("$.switchedOff").value(1))
                .andExpect(jsonPath("$.publicHomes").value(0));
        getAs(other, "/api/auth/me").andExpect(status().isOk());

        turn(owner, "alpha", true);
        getAs(login("admin@alpha.lk", PASSWORD), "/api/units/" + unit).andExpect(status().isOk());
        getAs(null, "/api/public/listings").andExpect(jsonPath("$.items", hasSize(1)));
        postAs(null, "/api/auth/accept-invite", tokenJson(invite, PASSWORD)).andExpect(status().isOk());
    }

    @Test
    void theDailyJobWaitsWhileACompanyIsOff() throws Exception {
        MockHttpSession admin = signUp("alpha");
        createUser(admin, "t@alpha.lk", "TENANT");
        long unit = createUnit(admin, createProperty(admin, userId("admin@alpha.lk")), "45000", "AVAILABLE");
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Colombo"));
        LocalDate start = today.withDayOfMonth(1);
        rentOut(admin, unit, userId("t@alpha.lk"), start, start.plusMonths(6).minusDays(1), 1);
        int bills = count("invoices");
        int emails = count("notifications");
        MockHttpSession owner = owner();
        LocalDate later = start.plusMonths(2).plusDays(19);

        turn(owner, "alpha", false);
        billing.createInvoices(later);
        billing.addLateFees(later);
        notifications.planReminders(start.plusDays(4));
        notifications.planReminders(start.plusMonths(6).minusDays(8));
        jdbc.update("update leases set end_date = ?", today.minusDays(1).isBefore(start) ? start : today.minusDays(1));
        leases.endFinished();
        assertThat(count("invoices")).isEqualTo(bills);
        assertThat(count("invoice_lines")).isEqualTo(bills);
        assertThat(count("notifications")).isEqualTo(emails);
        assertThat(jdbc.queryForObject("select status from leases", String.class)).isEqualTo("ACTIVE");
        jdbc.update("update leases set end_date = ?", start.plusMonths(6).minusDays(1));

        // Missing bills are made when the company is on again. They are due that day, so nobody is late because of us.
        turn(owner, "alpha", true);
        billing.createInvoices(later);
        assertThat(count("invoices")).isEqualTo(3);
        assertThat(jdbc.queryForObject("select count(*) from invoices where due_date = ?", Integer.class, later))
                .isEqualTo(2);
        billing.addLateFees(later);
        assertThat(jdbc.queryForObject("select count(*) from invoice_lines where type = 'LATE_FEE'", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void theInternalCompanyCannotBeSwitchedOff() throws Exception {
        MockHttpSession owner = owner();
        putAs(owner, COMPANIES + "/" + companyId("admin") + "/access", "{\"on\":false}").andExpect(status().isNotFound());
        putAs(owner, COMPANIES + "/999999/access", "{\"on\":false}").andExpect(status().isNotFound());
        putAs(owner, COMPANIES + "/999999/access", "{}").andExpect(status().isBadRequest());
        send(get("/api/owner/summary"), owner, null).andExpect(jsonPath("$.companies").value(0));
    }
}
