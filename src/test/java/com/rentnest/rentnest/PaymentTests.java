package com.rentnest.rentnest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.rentnest.rentnest.service.BillingService;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.ResultActions;

class PaymentTests extends ApiTest {
    private static final byte[] PDF = "%PDF-1.4 a bank slip".getBytes(StandardCharsets.UTF_8);
    private static final String NOTIFY = "/api/public/payments/payhere/notify";

    @TempDir
    static Path uploads;

    @Autowired BillingService billing;

    private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Colombo"));
    private final LocalDate month = today.withDayOfMonth(1);
    private MockHttpSession admin;
    private MockHttpSession tenant;
    private long property;
    private long unit;

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        registry.add("rentnest.upload-dir", () -> uploads.toString());
        registry.add("payhere.merchant-id", () -> "1211149");
        registry.add("payhere.merchant-secret", () -> "test-secret");
    }

    @BeforeEach
    void company() throws Exception {
        admin = signUp("alpha");
        tenant = join(admin, "t@alpha.lk", "TENANT");
        property = createProperty(admin, userId("admin@alpha.lk"));
        unit = createUnit(admin, property, "50000", "AVAILABLE");
    }

    // ---- Privacy

    @Test
    void companyACannotReachBillsOrPaymentsOfCompanyB() throws Exception {
        long bill = bill(activeLease(month, 0));
        long payment = idOfPayment(slip(tenant, bill, "1000", PDF).andExpect(status().isCreated()));
        String file = "/api/files/" + jdbc.queryForObject("select slip_file_id from payments", Long.class);
        MockHttpSession b = signUp("beta");
        MockHttpSession tenantB = join(b, "t@beta.lk", "TENANT");

        for (MockHttpSession other : List.of(b, tenantB)) {
            getAs(other, "/api/invoices").andExpect(jsonPath("$.items", hasSize(0)));
            getAs(other, "/api/invoices/summary").andExpect(jsonPath("$.openBills").value(0));
            getAs(other, "/api/invoices/" + bill).andExpect(status().isNotFound());
            getAs(other, "/api/payments").andExpect(jsonPath("$.items", hasSize(0)));
            getAs(other, "/api/payments/" + payment).andExpect(status().isNotFound());
            getAs(other, file).andExpect(status().isNotFound());
        }
        confirm(b, payment).andExpect(status().isNotFound());
        reject(b, payment, "No").andExpect(status().isNotFound());
        slip(tenantB, bill, "1000", PDF).andExpect(status().isNotFound());
        online(tenantB, bill, "1000").andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("select status from payments", String.class)).isEqualTo("PENDING");
    }

    @Test
    void otherTenantsAndStaffOfOtherPropertiesGetNotFound() throws Exception {
        long bill = bill(activeLease(month, 0));
        long payment = idOfPayment(slip(tenant, bill, "1000", PDF));
        MockHttpSession neighbour = join(admin, "n@alpha.lk", "TENANT");
        MockHttpSession manager = join(admin, "m@alpha.lk", "PROPERTY_MANAGER");
        MockHttpSession worker = join(admin, "w@alpha.lk", "WORKER");
        for (MockHttpSession other : List.of(neighbour, manager, worker)) {
            getAs(other, "/api/invoices/" + bill).andExpect(status().isNotFound());
            getAs(other, "/api/payments/" + payment).andExpect(status().isNotFound());
        }
        slip(neighbour, bill, "1", PDF).andExpect(status().isNotFound());
        online(neighbour, bill, "1").andExpect(status().isNotFound());
        confirm(manager, payment).andExpect(status().isNotFound());
        confirm(tenant, payment).andExpect(status().isForbidden());
        reject(tenant, payment, "x").andExpect(status().isForbidden());
        slip(admin, bill, "1", PDF).andExpect(status().isForbidden());
        online(admin, bill, "1").andExpect(status().isForbidden());

        putAs(admin, "/api/properties/" + property + "/managers", "{\"userIds\":[" + userId("m@alpha.lk") + "]}");
        confirm(manager, payment).andExpect(status().isOk());
    }

    // ---- Invoices

    @Test
    void theInvoiceJobCreatesEachMonthOnce() throws Exception {
        long lease = activeLease(month.minusMonths(4), 0);
        assertThat(count("select count(*) from invoices")).as("earlier months are not billed").isEqualTo(1);
        billing.createInvoices(today);
        billing.createInvoices(today);
        assertThat(count("select count(*) from invoices")).isEqualTo(1);

        // The server was off for a month.
        billing.createInvoices(month.plusMonths(2).plusDays(2));
        billing.createInvoices(month.plusMonths(2).plusDays(2));
        assertThat(jdbc.queryForList("select cast(period as char) from invoices where lease_id = ? order by period",
                String.class, lease)).containsExactly(month.toString(), month.plusMonths(1).toString(),
                        month.plusMonths(2).toString());
        assertThat(jdbc.queryForList("select cast(due_date as char) from invoices order by period", String.class)
                .subList(1, 3)).containsExactly(month.plusMonths(2).plusDays(2).toString(),
                        month.plusMonths(2).plusDays(4).toString());
        assertThat(count("select count(*) from invoice_lines")).isEqualTo(3);
        assertThat(month.plusMonths(2).getDayOfMonth()).isEqualTo(1);
    }

    @Test
    void theJobsCanRunAtTheSameMoment() throws Exception {
        activeLease(month, 0);
        LocalDate later = month.plusMonths(1);
        together(() -> {
            billing.createInvoices(later);
            billing.addLateFees(later.plusMonths(1));
            return 0;
        });
        assertThat(count("select count(*) from invoices")).isEqualTo(2);
        assertThat(count("select count(*) from invoice_lines where type = 'LATE_FEE'")).isEqualTo(2);
    }

    @Test
    void aPartMonthIsChargedByDays() throws Exception {
        LocalDate start = month.plusMonths(1).plusDays(9);
        long lease = activeLease(start, 0);
        assertThat(count("select count(*) from invoices")).as("the lease has not started").isZero();
        billing.createInvoices(start);
        int days = start.lengthOfMonth();
        getAs(tenant, "/api/invoices/" + bill(lease))
                .andExpect(jsonPath("$.bill.total").value(share(days - 9, days)))
                .andExpect(jsonPath("$.bill.dueDate").value(start.toString()))
                .andExpect(jsonPath("$.lines[0].description").value("Rent for %d of %d days".formatted(days - 9, days)));
    }

    @Test
    void endingEarlyWorksOutTheLastMonthAgain() throws Exception {
        long lease = activeLease(month, 0);
        billing.createInvoices(month.plusMonths(2));
        long middle = jdbc.queryForObject("select id from invoices where period = ?", Long.class, month.plusMonths(1));
        LocalDate lastDay = month.plusMonths(1).plusDays(9);
        postAs(admin, "/api/leases/" + lease + "/terminate",
                "{\"lastDay\":\"%s\",\"reason\":\"Moving\"}".formatted(lastDay)).andExpect(status().isOk());

        assertThat(count("select count(*) from invoices")).as("the later month is gone").isEqualTo(2);
        getAs(admin, "/api/invoices/" + middle)
                .andExpect(jsonPath("$.bill.total").value(share(10, lastDay.lengthOfMonth())));
        getAs(admin, "/api/invoices?filter=OPEN&leaseId=" + lease).andExpect(jsonPath("$.items", hasSize(2)));
        billing.createInvoices(month.plusMonths(2));
        assertThat(count("select count(*) from invoices")).isEqualTo(2);
    }

    @Test
    void endingEarlyKeepsABillThatHasAPayment() throws Exception {
        long lease = activeLease(month, 0);
        billing.createInvoices(month.plusMonths(2));
        long last = jdbc.queryForObject("select id from invoices where period = ?", Long.class, month.plusMonths(2));
        confirm(admin, idOfPayment(slip(tenant, last, "20000", PDF))).andExpect(status().isOk());
        postAs(admin, "/api/leases/" + lease + "/terminate", "{\"lastDay\":\"%s\",\"reason\":\"Moving\"}"
                .formatted(month.plusMonths(1).plusDays(9))).andExpect(status().isOk());
        getAs(admin, "/api/invoices/" + last).andExpect(jsonPath("$.bill.total").value(0))
                .andExpect(jsonPath("$.bill.balance").value(0)).andExpect(jsonPath("$.bill.overpaid").value(20000.0))
                .andExpect(jsonPath("$.bill.status").value("PAID"));
    }

    // ---- Late fees

    @Test
    void theLateFeeWaitsForTheGraceDaysAndIsAddedOnce() throws Exception {
        long bill = bill(activeLease(month, 3));
        LocalDate due = LocalDate.of(2026, 12, 5);
        jdbc.update("update invoices set due_date = ?", due);
        billing.addLateFees(LocalDate.of(2026, 12, 8));
        assertThat(lateFees()).isZero();
        billing.addLateFees(LocalDate.of(2026, 12, 9));
        billing.addLateFees(LocalDate.of(2026, 12, 9));
        billing.addLateFees(LocalDate.of(2027, 1, 9));
        assertThat(lateFees()).isEqualTo(1);
        getAs(tenant, "/api/invoices/" + bill).andExpect(jsonPath("$.bill.total").value(51000.0));
    }

    @Test
    void withNoGraceDaysTheFeeIsAddedOnTheNextDay() throws Exception {
        activeLease(month, 0);
        jdbc.update("update invoices set due_date = '2026-12-05'");
        billing.addLateFees(LocalDate.of(2026, 12, 5));
        assertThat(lateFees()).isZero();
        billing.addLateFees(LocalDate.of(2026, 12, 6));
        assertThat(lateFees()).isEqualTo(1);
    }

    @Test
    void aWaitingSlipHoldsTheLateFeeUntilItIsChecked() throws Exception {
        long bill = bill(activeLease(month, 0));
        LocalDate later = month.plusMonths(2);
        long payment = idOfPayment(slip(tenant, bill, "50000", PDF));
        billing.addLateFees(later);
        assertThat(lateFees()).isZero();
        reject(admin, payment, "Wrong account").andExpect(status().isOk());
        billing.addLateFees(later);
        assertThat(lateFees()).isEqualTo(1);

        // A paid bill never gets one.
        jdbc.update("delete from invoice_lines where type = 'LATE_FEE'");
        confirm(admin, idOfPayment(slip(tenant, bill, "50000", PDF)));
        billing.addLateFees(later);
        assertThat(lateFees()).isZero();
    }

    // ---- Slips

    @Test
    void theBalanceOfTheSpecExampleIs21000() throws Exception {
        long bill = bill(activeLease(month, 0));
        jdbc.update("update invoices set due_date = ?", today.minusDays(2));
        billing.addLateFees(today);
        long payment = idOfPayment(slip(tenant, bill, "30000", PDF).andExpect(status().isCreated())
                .andExpect(jsonPath("$.bill.balance").value(51000.0)).andExpect(jsonPath("$.bill.waiting").value(30000.0))
                .andExpect(jsonPath("$.bill.available").value(21000.0)).andExpect(jsonPath("$.balanceAfter").value(21000.0)));
        getAs(admin, "/api/payments?status=PENDING").andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].bill.tenantName").value("Kamala Silva"))
                .andExpect(jsonPath("$.items[0].payment.slipType").value("PDF"));
        confirm(admin, payment).andExpect(status().isOk()).andExpect(jsonPath("$.bill.balance").value(21000.0))
                .andExpect(jsonPath("$.payment.reviewedBy").value("Nimal Perera"))
                .andExpect(jsonPath("$.bill.status").value("PART_PAID")).andExpect(jsonPath("$.bill.late").value(true));
        getAs(tenant, "/api/invoices/summary").andExpect(jsonPath("$.owed").value(21000.0))
                .andExpect(jsonPath("$.lateBills").value(1));
        getAs(admin, "/api/invoices?filter=LATE").andExpect(jsonPath("$.items", hasSize(1)));
        getAs(admin, "/api/audit-logs").andExpect(jsonPath("$.items[0].action").value("PAYMENT_CONFIRMED"))
                .andExpect(jsonPath("$.items[0].newValue").value("30000.00"));

        confirm(admin, idOfPayment(slip(tenant, bill, "21000", PDF))).andExpect(jsonPath("$.bill.status").value("PAID"))
                .andExpect(jsonPath("$.bill.late").value(false));
        getAs(tenant, "/api/invoices?filter=PAID").andExpect(jsonPath("$.items", hasSize(1)));
        slip(tenant, bill, "1", PDF).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void aPaymentCannotBeMoreThanWhatIsLeft() throws Exception {
        long bill = bill(activeLease(month, 0));
        slip(tenant, bill, "50000.01", PDF).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.amount").value("You can pay at most Rs. 50,000"));
        slip(tenant, bill, "0", PDF).andExpect(status().isBadRequest());
        slip(tenant, bill, "-5", PDF).andExpect(status().isBadRequest());
        slip(tenant, bill, "10.555", PDF).andExpect(status().isBadRequest());
        slip(tenant, bill, "30000", PDF).andExpect(status().isCreated());
        slip(tenant, bill, "20001", PDF).andExpect(jsonPath("$.fields.amount").exists());
        online(tenant, bill, "20001").andExpect(jsonPath("$.fields.amount").exists());
        assertThat(count("select count(*) from files")).as("refused slips leave no file").isEqualTo(1);
        try (var files = Files.list(uploads)) {
            assertThat(files.count()).isGreaterThanOrEqualTo(1);
        }
        slip(tenant, bill, "20000", PDF).andExpect(status().isCreated());
        slip(tenant, bill, "1", PDF).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message", containsString("already covers")));
    }

    @Test
    void twoSlipsAtTheSameMomentCannotPassTheBalance() throws Exception {
        long bill = bill(activeLease(month, 0));
        List<Integer> results = together(
                () -> slip(tenant, bill, "30000", PDF).andReturn().getResponse().getStatus());
        assertThat(results).containsExactlyInAnyOrder(201, 400, 400);
    }

    @Test
    void confirmingTwiceCountsOnce() throws Exception {
        long bill = bill(activeLease(month, 0));
        long payment = idOfPayment(slip(tenant, bill, "30000", PDF));
        List<Integer> results = together(() -> confirm(admin, payment).andReturn().getResponse().getStatus());
        assertThat(results).containsExactlyInAnyOrder(200, 409, 409);
        reject(admin, payment, "Late").andExpect(status().isConflict());
        getAs(admin, "/api/invoices/" + bill).andExpect(jsonPath("$.bill.balance").value(20000.0));
        assertThat(count("select count(*) from audit_logs")).isEqualTo(1);
    }

    @Test
    void aRejectionNeedsAReasonAndTheTenantSeesIt() throws Exception {
        long bill = bill(activeLease(month, 0));
        long payment = idOfPayment(slip(tenant, bill, "30000", PDF));
        reject(admin, payment, " ").andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.reason").exists());
        reject(admin, payment, "The photo is not clear").andExpect(status().isOk())
                .andExpect(jsonPath("$.balanceAfter").value(50000.0));
        getAs(tenant, "/api/invoices/" + bill).andExpect(jsonPath("$.bill.available").value(50000.0))
                .andExpect(jsonPath("$.payments[0].status").value("REJECTED"))
                .andExpect(jsonPath("$.payments[0].rejectionReason").value("The photo is not clear"));
        getAs(admin, "/api/audit-logs").andExpect(jsonPath("$.items[0].action").value("PAYMENT_REJECTED"));
    }

    @Test
    void aSlipMustBeARealPhotoOrPdfWithASensibleDate() throws Exception {
        long bill = bill(activeLease(month, 0));
        slip(tenant, bill, "10", "<html>".getBytes(StandardCharsets.UTF_8)).andExpect(status().is4xxClientError());
        slip(tenant, bill, "10", new byte[0]).andExpect(status().is4xxClientError());
        slip(tenant, bill, "10", PDF, today.plusDays(1)).andExpect(jsonPath("$.fields.paidOn").exists());
        slip(tenant, bill, "10", PDF, today.minusYears(2)).andExpect(jsonPath("$.fields.paidOn").exists());

        ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB), "jpg", jpeg);
        slip(tenant, bill, "10", jpeg.toByteArray()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.payment.slipType").value("IMAGE"));
        String url = JsonPath.read(slip(tenant, bill, "10", PDF).andReturn().getResponse().getContentAsString(),
                "$.payment.slipUrl");
        for (MockHttpSession allowed : List.of(tenant, admin)) {
            getAs(allowed, url).andExpect(status().isOk()).andExpect(content().contentType("application/pdf"))
                    .andExpect(header().string("X-Content-Type-Options", "nosniff")).andExpect(content().bytes(PDF));
        }
    }

    // ---- PayHere

    @Test
    void onlyASignedNoticeConfirmsAnOnlinePayment() throws Exception {
        long bill = bill(activeLease(month, 0));
        String order = startOnline(bill, "30000");
        getAs(tenant, "/api/payments").andExpect(jsonPath("$.items", hasSize(0)));
        getAs(tenant, "/api/invoices/" + bill).andExpect(jsonPath("$.bill.available").value(50000.0))
                .andExpect(jsonPath("$.onlinePayment").value(true)).andExpect(jsonPath("$.payments", hasSize(0)));
        long payment = jdbc.queryForObject("select id from payments", Long.class);
        // Staff review slips only.
        confirm(admin, payment).andExpect(status().isNotFound());

        notice("1211149", order, "30000.00", "LKR", "2", "0".repeat(32)).andExpect(status().isForbidden());
        notice("999", order, "30000.00", "LKR", "2", sign("999", order, "30000.00", "LKR", "2"))
                .andExpect(status().isForbidden());
        signed(order, "1.00", "LKR", "2").andExpect(status().isUnprocessableEntity());
        signed(order, "30000.00", "USD", "2").andExpect(status().isUnprocessableEntity());
        signed("RN-unknown", "30000.00", "LKR", "2").andExpect(status().isNotFound());
        signed(order, "30000.00", "LKR", "0").andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select status from payments", String.class)).isEqualTo("PENDING");

        signed(order, "30000.00", "LKR", "2").andExpect(status().isOk());
        signed(order, "30000.00", "LKR", "2").andExpect(status().isOk());
        signed(order, "30000.00", "LKR", "-2").andExpect(status().isOk());
        getAs(tenant, "/api/payments/" + payment).andExpect(jsonPath("$.payment.status").value("CONFIRMED"))
                .andExpect(jsonPath("$.payment.paidOn").value(today.toString()))
                .andExpect(jsonPath("$.bill.balance").value(20000.0));
    }

    @Test
    void aFailedPaymentCanStillSucceedButABankTakeBackIsFinal() throws Exception {
        long bill = bill(activeLease(month, 0));
        String order = startOnline(bill, "50000");
        signed(order, "50000.00", "LKR", "-2").andExpect(status().isOk());
        getAs(tenant, "/api/invoices/" + bill).andExpect(jsonPath("$.payments[0].status").value("FAILED"));
        signed(order, "50000.00", "LKR", "2").andExpect(status().isOk());
        getAs(tenant, "/api/invoices/" + bill).andExpect(jsonPath("$.bill.status").value("PAID"));
        signed(order, "50000.00", "LKR", "-3").andExpect(status().isOk());
        signed(order, "50000.00", "LKR", "2").andExpect(status().isOk());
        getAs(tenant, "/api/invoices/" + bill).andExpect(jsonPath("$.bill.status").value("UNPAID"))
                .andExpect(jsonPath("$.bill.balance").value(50000.0))
                .andExpect(jsonPath("$.payments[0].rejectionReason", containsString("bank")));
    }

    @Test
    void moneyThatArrivesTwiceIsRecordedAndFlagged() throws Exception {
        long bill = bill(activeLease(month, 0));
        String order = startOnline(bill, "50000");
        confirm(admin, idOfPayment(slip(tenant, bill, "50000", PDF))).andExpect(status().isOk());
        signed(order, "50000.00", "LKR", "2").andExpect(status().isOk());
        getAs(admin, "/api/invoices/" + bill).andExpect(jsonPath("$.bill.overpaid").value(50000.0))
                .andExpect(jsonPath("$.bill.balance").value(0.0));
    }

    @Test
    void theCheckoutIsSignedAndDoesNotContainTheSecret() throws Exception {
        long bill = bill(activeLease(month, 0));
        String json = online(tenant, bill, "1234.5").andExpect(status().isCreated())
                .andExpect(jsonPath("$.action", startsWith("https://sandbox.payhere.lk/")))
                .andExpect(jsonPath("$.fields.amount").value("1234.50"))
                .andExpect(jsonPath("$.fields.currency").value("LKR")).andReturn().getResponse().getContentAsString();
        String order = JsonPath.read(json, "$.fields.order_id");
        assertThat((String) JsonPath.read(json, "$.fields.hash"))
                .isEqualTo(md5("1211149" + order + "1234.50LKR" + md5("test-secret")));
        assertThat(json).doesNotContain("test-secret").doesNotContain(md5("test-secret"));
    }

    // ---- Helpers

    private long activeLease(LocalDate start, int graceDays) throws Exception {
        long id = idOf(postAs(admin, "/api/leases", """
                {"unitId":%d,"tenantId":%d,"startDate":"%s","endDate":"%s","rent":50000,"deposit":0,"dueDay":5,
                 "lateFee":1000,"lateGraceDays":%d,"occupants":2,"clauses":[]}"""
                .formatted(unit, userId("t@alpha.lk"), start, month.plusYears(1).minusDays(1), graceDays))
                .andExpect(status().isCreated()));
        postAs(admin, "/api/leases/" + id + "/activate", null).andExpect(status().isOk());
        return id;
    }

    private long bill(long lease) {
        return jdbc.queryForObject("select min(id) from invoices where lease_id = ?", Long.class, lease);
    }

    private static double share(int days, int daysInMonth) {
        return new BigDecimal(50000 * days).divide(new BigDecimal(daysInMonth), 2, RoundingMode.HALF_UP).doubleValue();
    }

    private int lateFees() {
        return count("select count(*) from invoice_lines where type = 'LATE_FEE'");
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    private ResultActions slip(MockHttpSession session, long bill, String amount, byte[] file) throws Exception {
        return slip(session, bill, amount, file, today);
    }

    private ResultActions slip(MockHttpSession session, long bill, String amount, byte[] file, LocalDate paidOn)
            throws Exception {
        var request = multipart("/api/invoices/" + bill + "/payments/slip")
                .file(new MockMultipartFile("file", "slip", "application/octet-stream", file));
        request.param("amount", amount).param("paidOn", paidOn.toString());
        return send(request, session, null);
    }

    private static long idOfPayment(ResultActions actions) throws Exception {
        return ((Number) JsonPath.read(actions.andReturn().getResponse().getContentAsString(), "$.payment.id")).longValue();
    }

    private ResultActions confirm(MockHttpSession session, long payment) throws Exception {
        return postAs(session, "/api/payments/" + payment + "/confirm", null);
    }

    private ResultActions reject(MockHttpSession session, long payment, String reason) throws Exception {
        return postAs(session, "/api/payments/" + payment + "/reject", "{\"reason\":\"" + reason + "\"}");
    }

    private ResultActions online(MockHttpSession session, long bill, String amount) throws Exception {
        return postAs(session, "/api/invoices/" + bill + "/payments/online", "{\"amount\":" + amount + "}");
    }

    private String startOnline(long bill, String amount) throws Exception {
        return JsonPath.read(online(tenant, bill, amount).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString(), "$.fields.order_id");
    }

    private ResultActions signed(String order, String amount, String currency, String code) throws Exception {
        return notice("1211149", order, amount, currency, code, sign("1211149", order, amount, currency, code));
    }

    /** Sent as PayHere does it: a form with no login and no CSRF token. */
    private ResultActions notice(String merchant, String order, String amount, String currency, String code,
            String signature) throws Exception {
        return mvc.perform(post(NOTIFY).param("merchant_id", merchant).param("order_id", order)
                .param("payment_id", "320025").param("payhere_amount", amount).param("payhere_currency", currency)
                .param("status_code", code).param("md5sig", signature));
    }

    private static String sign(String merchant, String order, String amount, String currency, String code)
            throws Exception {
        return md5(merchant + order + amount + currency + code + md5("test-secret"));
    }

    private static String md5(String text) throws Exception {
        return HexFormat.of().withUpperCase()
                .formatHex(MessageDigest.getInstance("MD5").digest(text.getBytes(StandardCharsets.UTF_8)));
    }

    private static <T> List<T> together(Callable<T> call) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(3);
        try {
            List<T> results = new ArrayList<>();
            for (Future<T> result : executor.invokeAll(List.of(call, call, call))) {
                results.add(result.get());
            }
            return results;
        } finally {
            executor.shutdownNow();
        }
    }
}
