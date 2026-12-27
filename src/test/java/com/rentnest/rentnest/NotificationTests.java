package com.rentnest.rentnest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.rentnest.rentnest.service.LeaseService;
import com.rentnest.rentnest.service.NotificationService;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;

class NotificationTests extends ApiTest {
    private static final ZoneId SRI_LANKA = ZoneId.of("Asia/Colombo");

    @Autowired NotificationService notifications;
    @Autowired LeaseService leaseService;

    private final LocalDate today = LocalDate.now(SRI_LANKA);
    private MockHttpSession admin;
    private MockHttpSession tenant;
    private long unit;
    private long lease;

    @BeforeEach
    void company() throws Exception {
        admin = signUp("alpha");
        tenant = join(admin, "t@alpha.lk", "TENANT");
        long property = createProperty(admin, userId("admin@alpha.lk"));
        unit = createUnit(admin, property, "50000", "AVAILABLE");
        lease = rentOut(admin, unit, userId("t@alpha.lk"), today.withDayOfMonth(1).minusMonths(3), today.plusYears(1), 2);
    }

    // ---- Rent reminders

    @Test
    void rentRemindersGoOutThreeTimesAndOnlyOnce() throws Exception {
        LocalDate due = today.plusDays(20);
        jdbc.update("update invoices set due_date = ?", due);
        assertThat(sentOn(due.minusDays(4))).isEmpty();
        assertThat(sentOn(due.minusDays(3))).singleElement().satisfies(e -> {
            assertThat(e.to()).isEqualTo("t@alpha.lk");
            assertThat(e.text()).contains("is due on", "Rs. ", "/tenant");
        });
        assertThat(sentOn(due.minusDays(3))).as("the job ran twice").isEmpty();
        assertThat(sentOn(due.minusDays(1))).isEmpty();
        assertThat(sentOn(due)).singleElement().satisfies(e -> assertThat(e.text()).contains("is due today"));
        assertThat(sentOn(due.plusDays(2))).isEmpty();
        assertThat(sentOn(due.plusDays(3))).singleElement().satisfies(e -> assertThat(e.text()).contains("was due on"));
        assertThat(sentOn(due.plusDays(9))).isEmpty();
    }

    @Test
    void aMissedDayIsCaughtUpWithOneReminder() {
        jdbc.update("update invoices set due_date = ?", today.plusDays(20));
        assertThat(sentOn(today.plusDays(18))).hasSize(1);
    }

    @Test
    void remindersWaitForTheMorning() {
        jdbc.update("update invoices set due_date = ?", today);
        notifications.planReminders(today);
        assertThat(sendAt(today, 1)).isEmpty();
        assertThat(sendAt(today, 21)).isEmpty();
        assertThat(sendAt(today, 9)).hasSize(1);
    }

    @Test
    void aBillCoveredByASlipOrPaidGetsNoReminder() throws Exception {
        jdbc.update("update invoices set due_date = ?", today);
        long payment = sendSlip("50000");
        mail.sent.clear();
        jdbc.update("delete from notifications");
        notifications.planReminders(today);
        assertThat(sendAt(today, 9)).isEmpty();
        assertThat(jdbc.queryForObject("select status from notifications", String.class)).isEqualTo("SKIPPED");
        postAs(admin, "/api/payments/" + payment + "/confirm", null).andExpect(status().isOk());
        jdbc.update("delete from notifications");
        notifications.planReminders(today.plusDays(3));
        assertThat(jdbc.queryForObject("select count(*) from notifications", Integer.class)).isZero();
    }

    // ---- Lease warnings

    @Test
    void theLandlordIsWarnedSixtyThirtyAndSevenDaysBefore() {
        jdbc.update("delete from invoice_lines");
        jdbc.update("delete from invoices");
        LocalDate end = today.plusYears(1);
        assertThat(sentOn(end.minusDays(61))).isEmpty();
        assertThat(sentOn(end.minusDays(60))).singleElement().satisfies(e -> {
            assertThat(e.to()).isEqualTo("admin@alpha.lk");
            assertThat(e.text()).contains("in 60 days", "/landlord/leases/" + lease);
        });
        assertThat(sentOn(end.minusDays(59))).isEmpty();
        assertThat(sentOn(end.minusDays(30))).hasSize(1);
        assertThat(sentOn(end.minusDays(7))).hasSize(1);
        assertThat(sentOn(end)).isEmpty();
    }

    @Test
    void planningToListAgainStopsTheWarningAndListsTheUnit() throws Exception {
        jdbc.update("update leases set end_date = ?", today.plusDays(20));
        getAs(admin, "/api/leases/ending").andExpect(jsonPath("$", hasSize(1))).andExpect(jsonPath("$[0].daysLeft").value(20));
        relist(admin, true).andExpect(status().isOk()).andExpect(jsonPath("$.relist").value(true));
        getAs(admin, "/api/leases/ending").andExpect(jsonPath("$", hasSize(0)));
        relist(admin, false).andExpect(jsonPath("$.relist").value(false));
        getAs(admin, "/api/leases/ending").andExpect(jsonPath("$", hasSize(1)));

        // A renewal draft does not end the warning, an active renewal does.
        long next = idOf(postAs(admin, "/api/leases/" + lease + "/renew", null));
        getAs(admin, "/api/leases/ending").andExpect(jsonPath("$", hasSize(1)));
        postAs(admin, "/api/leases/" + next + "/activate", null).andExpect(status().isOk());
        getAs(admin, "/api/leases/ending").andExpect(jsonPath("$", hasSize(0)));
        relist(admin, true).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void theUnitIsListedWhenThePlannedLeaseEnds() throws Exception {
        relist(admin, true).andExpect(status().isOk());
        jdbc.update("update leases set end_date = ?", today.minusDays(1));
        leaseService.endFinished();
        assertThat(jdbc.queryForObject("select status from units", String.class)).isEqualTo("AVAILABLE");
        relist(admin, false).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void otherPeopleCannotSeeOrPlanTheEnd() throws Exception {
        jdbc.update("update leases set end_date = ?", today.plusDays(20));
        MockHttpSession b = signUp("beta");
        for (MockHttpSession other : List.of(b, join(admin, "l@alpha.lk", "LANDLORD"))) {
            getAs(other, "/api/leases/ending").andExpect(jsonPath("$", hasSize(0)));
            relist(other, true).andExpect(status().isNotFound());
        }
        getAs(tenant, "/api/leases/ending").andExpect(status().isForbidden());
        relist(tenant, true).andExpect(status().isForbidden());
    }

    // ---- Emails after an action

    @Test
    void slipsAndTheirAnswersAreEmailed() throws Exception {
        long payment = sendSlip("1000");
        assertThat(sendAt(today, 23)).singleElement().satisfies(e -> {
            assertThat(e.to()).isEqualTo("admin@alpha.lk");
            assertThat(e.text()).contains("Rs. 1,000", "/landlord/payments/" + payment);
        });
        postAs(admin, "/api/payments/" + payment + "/reject", "{\"reason\":\"Not clear\"}").andExpect(status().isOk());
        assertThat(sendAt(today, 23)).singleElement().satisfies(e -> {
            assertThat(e.to()).isEqualTo("t@alpha.lk");
            assertThat(e.text()).contains("Reason: Not clear");
        });
        postAs(admin, "/api/payments/" + sendSlip("1000") + "/confirm", null).andExpect(status().isOk());
        assertThat(sendAt(today, 23)).as("the slip was checked before the staff email went out").singleElement()
                .satisfies(e -> assertThat(e.text()).contains("Your payment of Rs. 1,000"));
    }

    @Test
    void repairEmailsReachThePeopleWhoAct() throws Exception {
        MockHttpSession worker = join(admin, "w@alpha.lk", "WORKER");
        join(admin, "m@alpha.lk", "PROPERTY_MANAGER");
        putAs(admin, "/api/properties/" + jdbc.queryForObject("select id from properties", Long.class) + "/managers",
                "{\"userIds\":[" + userId("m@alpha.lk") + "]}");
        long id = idOf(postAs(tenant, "/api/maintenance",
                "{\"unitId\":%d,\"title\":\"Tap\\r\\nBcc: x@y.lk\",\"urgency\":\"URGENT\"}".formatted(unit)));
        assertThat(sendAt(today, 23)).extracting(Email::to).containsExactlyInAnyOrder("admin@alpha.lk", "m@alpha.lk");
        assertThat(mail.sent).allSatisfy(e -> assertThat(e.subject()).startsWith("Urgent:"));
        String path = "/api/maintenance/" + id;
        postAs(admin, path + "/assign", "{\"workerId\":" + userId("w@alpha.lk") + "}").andExpect(status().isOk());
        assertThat(sendAt(today, 23)).singleElement().satisfies(e -> {
            assertThat(e.to()).isEqualTo("w@alpha.lk");
            assertThat(e.text()).contains("12 Secret Lane", "/worker/jobs/" + id);
        });
        postAs(worker, path + "/status", "{\"status\":\"IN_PROGRESS\"}");
        postAs(worker, path + "/status", "{\"status\":\"FIXED\"}").andExpect(status().isOk());
        assertThat(sendAt(today, 23)).singleElement().satisfies(e -> assertThat(e.to()).isEqualTo("t@alpha.lk"));
        assertThat(mail.sent).allSatisfy(e -> assertThat(e.subject()).contains("Bcc").doesNotContain("\n", "\r"));
        postAs(tenant, path + "/status", "{\"status\":\"ASSIGNED\",\"note\":\"Still drips\"}").andExpect(status().isOk());
        assertThat(sendAt(today, 23)).singleElement().satisfies(e -> assertThat(e.to()).isEqualTo("w@alpha.lk"));
    }

    @Test
    void aMailProblemIsTriedAgainAndNeverUndoesTheChange() throws Exception {
        mail.down = true;
        long payment = sendSlip("1000");
        Instant now = at(today, 23);
        notifications.sendDue(now);
        assertThat(jdbc.queryForObject("select attempts from notifications", Integer.class)).isEqualTo(1);
        notifications.sendDue(now.plusSeconds(60));
        assertThat(jdbc.queryForObject("select attempts from notifications", Integer.class)).isEqualTo(1);
        getAs(tenant, "/api/payments/" + payment).andExpect(status().isOk());
        for (int i = 1; i < 6; i++) {
            notifications.sendDue(now.plusSeconds(100_000L * i));
        }
        assertThat(jdbc.queryForMap("select status, attempts from notifications")).containsEntry("status", "FAILED")
                .containsEntry("attempts", 5);
    }

    @Test
    void aDeactivatedUserGetsNoEmail() throws Exception {
        jdbc.update("update invoices set due_date = ?", today);
        jdbc.update("update users set active = false where email = 't@alpha.lk'");
        assertThat(sentOn(today)).isEmpty();
    }

    private List<Email> sentOn(LocalDate day) {
        notifications.planReminders(day);
        return sendAt(day, 9);
    }

    private List<Email> sendAt(LocalDate day, int hour) {
        mail.sent.clear();
        notifications.sendDue(at(day, hour));
        return List.copyOf(mail.sent);
    }

    private static Instant at(LocalDate day, int hour) {
        return day.atTime(LocalTime.of(hour, hour == 23 ? 59 : 0)).atZone(SRI_LANKA).toInstant();
    }

    private org.springframework.test.web.servlet.ResultActions relist(MockHttpSession session, boolean relist)
            throws Exception {
        return putAs(session, "/api/leases/" + lease + "/relist", "{\"relist\":" + relist + "}");
    }

    private long sendSlip(String amount) throws Exception {
        long invoice = jdbc.queryForObject("select max(id) from invoices", Long.class);
        var request = multipart("/api/invoices/" + invoice + "/payments/slip")
                .file(new MockMultipartFile("file", "slip.pdf", "application/pdf", "%PDF-1.4".getBytes()));
        request.param("amount", amount).param("paidOn", today.toString());
        String sent = send(request, tenant, null).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(sent, "$.payment.id")).longValue();
    }
}
