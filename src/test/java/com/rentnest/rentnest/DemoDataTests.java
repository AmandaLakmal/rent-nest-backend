package com.rentnest.rentnest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.rentnest.rentnest.config.DemoDataRunner;
import com.rentnest.rentnest.service.BillingService;
import com.rentnest.rentnest.service.DemoDataService;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

class DemoDataTests extends ApiTest {
    private static final ZoneId SRI_LANKA = ZoneId.of("Asia/Colombo");

    @TempDir
    static Path uploads;

    @Autowired DemoDataService demo;
    @Autowired BillingService billing;
    @Autowired Clock clock;

    @DynamicPropertySource
    static void uploadDir(DynamicPropertyRegistry registry) {
        registry.add("rentnest.upload-dir", () -> uploads.toString());
    }

    private int count(String table) {
        return jdbc.queryForObject("select count(*) from " + table, Integer.class);
    }

    @Test
    void nothingIsAddedWithoutAGoodPassword() {
        new DemoDataRunner(demo, clock, "").run(null);
        new DemoDataRunner(demo, clock, "short").run(null);
        assertThat(count("companies")).isZero();
    }

    @Test
    void itIsAddedOnceAndLeavesOtherCompaniesAlone() throws Exception {
        MockHttpSession real = signUp("alpha");
        createProperty(real, userId("admin@alpha.lk"));
        new DemoDataRunner(demo, clock, PASSWORD).run(null);
        int payments = count("payments");
        assertThat(count("companies")).isEqualTo(3);
        assertThat(demo.load(PASSWORD, clock.instant())).isFalse();
        assertThat(count("companies")).isEqualTo(3);
        assertThat(count("payments")).isEqualTo(payments);

        getAs(real, "/api/properties").andExpect(jsonPath("$.items", hasSize(1)));
        getAs(real, "/api/users").andExpect(jsonPath("$.items", hasSize(1)));
        getAs(real, "/api/leases").andExpect(jsonPath("$.items", hasSize(0)));
        assertThat(count("notifications")).isZero();
        assertThat(mail.sent).isEmpty();
    }

    @Test
    void aProblemAddsNothingAtAll() throws Exception {
        signUp("demo2");
        assertThatThrownBy(() -> demo.load(PASSWORD, clock.instant())).isInstanceOf(IllegalStateException.class);
        assertThat(count("companies")).isEqualTo(1);
        assertThat(count("users")).isEqualTo(1);
        // The runner must not stop the application.
        new DemoDataRunner(demo, clock, PASSWORD).run(null);
    }

    @Test
    void eachRoleHasSomethingToShow() throws Exception {
        demo.load(PASSWORD, clock.instant());
        MockHttpSession landlord = login("landlord@example.com", PASSWORD);
        getAs(landlord, "/api/reports/summary").andExpect(status().isOk())
                .andExpect(jsonPath("$.warnings", hasSize(1)))
                .andExpect(jsonPath("$.warnings[0].tenantName").value("Dilini Rathnayake"))
                .andExpect(jsonPath("$.warnings[0].daysLate", contains(1, 3, 6)))
                .andExpect(jsonPath("$.waiting").value(30000.0));
        getAs(landlord, "/api/properties").andExpect(jsonPath("$.items", hasSize(2)));
        getAs(landlord, "/api/leases/ending").andExpect(jsonPath("$", hasSize(1)));
        getAs(landlord, "/api/utility-bills").andExpect(jsonPath("$.items[0].amount").value(12000.0));
        String slips = getAs(landlord, "/api/payments?status=PENDING").andExpect(jsonPath("$.items", hasSize(1)))
                .andReturn().getResponse().getContentAsString();
        long file = jdbc.queryForObject("select slip_file_id from payments where status = 'PENDING'", Long.class);
        byte[] pdf = getAs(landlord, "/api/files/" + file).andExpect(status().isOk()).andReturn().getResponse()
                .getContentAsByteArray();
        assertThat(new String(pdf)).startsWith("%PDF-").contains("Rs. 30,000", "Kasun Wijesinghe");
        postAs(landlord, "/api/payments/" + ((List<Integer>) JsonPath.read(slips, "$.items[*].payment.id")).get(0)
                + "/confirm", null).andExpect(status().isOk());

        getAs(login("manager@example.com", PASSWORD), "/api/properties").andExpect(jsonPath("$.items", hasSize(2)));

        MockHttpSession tenant = login("tenant@example.com", PASSWORD);
        getAs(tenant, "/api/invoices?filter=OPEN").andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].total").value(52200.0))
                .andExpect(jsonPath("$.items[0].available").value(22200.0));
        getAs(tenant, "/api/maintenance?filter=ALL").andExpect(jsonPath("$.items", hasSize(2)));

        getAs(login("worker@example.com", PASSWORD), "/api/maintenance?filter=WORKING")
                .andExpect(jsonPath("$.items", hasSize(2)));

        MockHttpSession admin = login("admin@example.com", PASSWORD);
        getAs(admin, "/api/properties").andExpect(jsonPath("$.items", hasSize(5)));
        getAs(admin, "/api/enquiries").andExpect(jsonPath("$.items", hasSize(3)));
        getAs(admin, "/api/reports/income").andExpect(jsonPath("$.repairCosts").value(35000.0))
                .andExpect(jsonPath("$.emptyUnits").value(5));
        getAs(admin, "/api/audit-logs").andExpect(jsonPath("$.items", hasSize(20)));

        MockHttpSession other = login("admin2@example.com", PASSWORD);
        getAs(other, "/api/properties").andExpect(jsonPath("$.items", hasSize(3)));
        getAs(other, "/api/leases").andExpect(jsonPath("$.items", hasSize(0)));
        getAs(other, "/api/files/" + file).andExpect(status().isNotFound());
        getAs(null, "/api/public/listings").andExpect(jsonPath("$.items", hasSize(8)));
        getAs(null, "/api/public/listings?type=SHOP").andExpect(jsonPath("$.items", hasSize(3)));
        getAs(null, "/api/public/listings?district=KANDY").andExpect(jsonPath("$.items", hasSize(2)));
        getAs(null, "/api/public/listings?features=PARKING").andExpect(jsonPath("$.items", hasSize(4)));
    }

    /** The months are short, long or just begun, so every date rule is tried. */
    @ParameterizedTest
    @ValueSource(strings = {"2027-01-01", "2027-03-31", "2028-02-29", "2027-07-05", "2027-12-28"})
    void theDataIsCorrectOnAnyDay(String day) {
        LocalDate today = LocalDate.parse(day);
        Instant now = today.atTime(9, 30).atZone(SRI_LANKA).toInstant();
        demo.load(PASSWORD, now);

        assertThat(jdbc.queryForObject("select count(*) from payments where paid_on > ?", Integer.class, today)).isZero();
        for (String table : List.of("payments", "maintenance_history", "audit_logs", "enquiries", "inspections")) {
            Instant newest = jdbc.queryForObject("select max(created_at) from " + table, LocalDateTime.class)
                    .toInstant(ZoneOffset.UTC);
            assertThat(newest).as(table).isBeforeOrEqualTo(now);
        }
        // Six leases with seven bills, and one that ended after four.
        assertThat(count("invoices")).isEqualTo(46);
        // The saved status of every bill agrees with its lines and payments.
        List<Map<String, Object>> bills = jdbc.queryForList("""
                select i.status, (select sum(l.amount) from invoice_lines l where l.invoice_id = i.id) total,
                  (select coalesce(sum(p.amount), 0) from payments p where p.invoice_id = i.id and p.status = 'CONFIRMED') paid
                from invoices i""");
        assertThat(bills).allSatisfy(b -> {
            int left = ((BigDecimal) b.get("total")).compareTo((BigDecimal) b.get("paid"));
            boolean started = ((BigDecimal) b.get("paid")).signum() > 0;
            assertThat(left).isNotNegative();
            assertThat(b.get("status")).isEqualTo(left == 0 ? "PAID" : started ? "PART_PAID" : "UNPAID");
        });
        assertThat(jdbc.queryForObject("""
                select sum(l.amount) - (select sum(p.amount) from payments p where p.invoice_id = i.id
                  and p.status = 'CONFIRMED') from invoices i join invoice_lines l on l.invoice_id = i.id
                where i.status = 'PART_PAID' group by i.id""", Integer.class)).isEqualTo(8500);

        // The daily job finds nothing to repair, except the usual late fees.
        billing.createInvoices(today);
        billing.addLateFees(today);
        assertThat(count("invoices")).isEqualTo(46);
        assertThat(jdbc.queryForObject("select count(*) from invoice_lines where type = 'LATE_FEE' and invoice_id in"
                + " (select id from invoices where period < ?)", Integer.class, today.withDayOfMonth(1))).isEqualTo(1);
    }
}
