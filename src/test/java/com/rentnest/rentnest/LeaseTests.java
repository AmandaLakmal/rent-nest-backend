package com.rentnest.rentnest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.rentnest.rentnest.service.LeaseService;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMultipartHttpServletRequestBuilder;

class LeaseTests extends ApiTest {
    @TempDir
    static Path uploads;

    @Autowired LeaseService leaseService;

    private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Colombo"));
    private MockHttpSession admin;
    private MockHttpSession tenant;
    private long tenantId;
    private long property;
    private long unit;

    @DynamicPropertySource
    static void uploadDir(DynamicPropertyRegistry registry) {
        registry.add("rentnest.upload-dir", () -> uploads.toString());
    }

    @BeforeEach
    void company() throws Exception {
        admin = signUp("alpha");
        tenant = join(admin, "t@alpha.lk", "TENANT");
        tenantId = userId("t@alpha.lk");
        property = createProperty(admin, userId("admin@alpha.lk"));
        unit = createUnit(admin, property, "45000", "AVAILABLE");
    }

    @Test
    void companyACannotReachALeaseOfCompanyB() throws Exception {
        long lease = activeLease(today, today.plusYears(1));
        long record = createRecord(lease, "MOVE_IN");
        addDeduction(admin, lease, "1000", null).andExpect(status().isCreated());
        long deduction = jdbc.queryForObject("select id from deposit_deductions", Long.class);
        long room = jdbc.queryForObject("select id from inspection_items", Long.class);
        MockHttpSession b = signUp("beta");
        long unitB = createUnit(b, createProperty(b, userId("admin@beta.lk")), "1", "AVAILABLE");
        String path = "/api/leases/" + lease;

        getAs(b, "/api/leases").andExpect(jsonPath("$.items", hasSize(0)));
        getAs(b, "/api/leases/options").andExpect(jsonPath("$.units", hasSize(1)))
                .andExpect(jsonPath("$.tenants", hasSize(0)));
        getAs(b, path).andExpect(status().isNotFound());
        putAs(b, path, leaseJson(unitB, tenantId, today, today.plusYears(1))).andExpect(status().isNotFound());
        deleteAs(b, path).andExpect(status().isNotFound());
        postAs(b, path + "/activate", null).andExpect(status().isNotFound());
        postAs(b, path + "/renew", null).andExpect(status().isNotFound());
        terminate(b, lease, today).andExpect(status().isNotFound());
        getAs(b, path + "/inspections").andExpect(status().isNotFound());
        postAs(b, path + "/inspections", recordJson("MOVE_OUT")).andExpect(status().isNotFound());
        putAs(b, "/api/inspections/" + record, recordJson("MOVE_IN")).andExpect(status().isNotFound());
        addRoomPhoto(b, record, room).andExpect(status().isNotFound());
        deleteAs(b, "/api/inspections/" + record + "/photos/1").andExpect(status().isNotFound());
        getAs(b, path + "/deductions").andExpect(status().isNotFound());
        addDeduction(b, lease, "1", null).andExpect(status().isNotFound());
        deleteAs(b, "/api/deductions/" + deduction).andExpect(status().isNotFound());
        receiveDeposit(b, lease, today, "CASH").andExpect(status().isNotFound());
        deleteAs(b, path + "/deposit-received").andExpect(status().isNotFound());
        MockHttpSession tenantB = join(b, "t@beta.lk", "TENANT");
        getAs(tenantB, path).andExpect(status().isNotFound());
        acknowledge(tenantB, record, true, "x").andExpect(status().isNotFound());

        // Units and tenants of another company cannot be chosen.
        postAs(b, "/api/leases", leaseJson(unit, userId("t@beta.lk"), today, today.plusYears(1)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.unitId").exists());
        postAs(b, "/api/leases", leaseJson(unitB, tenantId, today, today.plusYears(1)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.tenantId").exists());
        getAs(admin, path).andExpect(status().isOk());
    }

    @Test
    void aTenantReadsOnlyTheirOwnLeasesAndNeverADraft() throws Exception {
        MockHttpSession other = join(admin, "o@alpha.lk", "TENANT");
        long lease = createLease(today, today.plusYears(1));
        String path = "/api/leases/" + lease;
        getAs(tenant, path).andExpect(status().isNotFound());
        getAs(tenant, "/api/leases").andExpect(jsonPath("$.items", hasSize(0)));

        postAs(admin, path + "/activate", null).andExpect(status().isOk());
        getAs(tenant, path).andExpect(status().isOk()).andExpect(jsonPath("$.clauses", hasSize(2)))
                .andExpect(jsonPath("$.address").value("12 Secret Lane, Nugegoda"));
        getAs(tenant, "/api/leases").andExpect(jsonPath("$.items", hasSize(1)));
        getAs(other, path).andExpect(status().isNotFound());
        getAs(other, path + "/inspections").andExpect(status().isNotFound());
        getAs(other, path + "/deductions").andExpect(status().isNotFound());

        // Reading is allowed, changing is not.
        getAs(tenant, "/api/leases/options").andExpect(status().isForbidden());
        postAs(tenant, "/api/leases", leaseJson(unit, tenantId, today, today.plusYears(1))).andExpect(status().isForbidden());
        terminate(tenant, lease, today).andExpect(status().isForbidden());
        addDeduction(tenant, lease, "1", null).andExpect(status().isForbidden());
        receiveDeposit(tenant, lease, today, "CASH").andExpect(status().isForbidden());
        deleteAs(tenant, path + "/deposit-received").andExpect(status().isForbidden());

        // A renewal stays hidden while it is a draft.
        postAs(admin, path + "/renew", null).andExpect(status().isCreated());
        getAs(tenant, path).andExpect(jsonPath("$.nextLeaseId").isEmpty());
        getAs(admin, path).andExpect(jsonPath("$.nextLeaseStatus").value("DRAFT"));
    }

    @Test
    void landlordsAndManagersReachOnlyLeasesOfTheirProperties() throws Exception {
        MockHttpSession landlord = join(admin, "l@alpha.lk", "LANDLORD");
        MockHttpSession manager = join(admin, "m@alpha.lk", "PROPERTY_MANAGER");
        long lease = activeLease(today, today.plusYears(1));
        for (MockHttpSession staff : List.of(landlord, manager)) {
            getAs(staff, "/api/leases/" + lease).andExpect(status().isNotFound());
            getAs(staff, "/api/leases/options").andExpect(jsonPath("$.units", hasSize(0)));
            terminate(staff, lease, today).andExpect(status().isNotFound());
        }
        putAs(admin, "/api/properties/" + property + "/managers", "{\"userIds\":[" + userId("m@alpha.lk") + "]}");
        getAs(manager, "/api/leases/" + lease).andExpect(status().isOk());
    }

    @Test
    void onlyADraftCanBeEditedOrDeleted() throws Exception {
        long lease = createLease(today, today.plusYears(1));
        String path = "/api/leases/" + lease;
        putAs(admin, path, leaseJson(unit, tenantId, today.plusDays(1), today.plusYears(1))).andExpect(status().isOk())
                .andExpect(jsonPath("$.startDate").value(today.plusDays(1).toString()));
        // The database keeps the same calendar day.
        assertThat(jdbc.queryForObject("select cast(start_date as char) from leases", String.class))
                .isEqualTo(today.plusDays(1).toString());

        postAs(admin, path + "/activate", null).andExpect(status().isOk());
        postAs(admin, path + "/activate", null).andExpect(status().isConflict());
        putAs(admin, path, leaseJson(unit, tenantId, today, today.plusYears(1))).andExpect(status().isConflict());
        deleteAs(admin, path).andExpect(status().isConflict());

        long draft = createLease(today.plusYears(2), today.plusYears(3));
        deleteAs(admin, "/api/leases/" + draft).andExpect(status().isNoContent());
        getAs(admin, "/api/leases/" + draft).andExpect(status().isNotFound());
    }

    @Test
    void wrongValuesAreExplainedOnTheField() throws Exception {
        postAs(admin, "/api/leases", leaseJson(unit, tenantId, today, today.minusDays(1))).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.endDate").exists());
        postAs(admin, "/api/leases", leaseJson(unit, userId("admin@alpha.lk"), today, today.plusYears(1)))
                .andExpect(jsonPath("$.fields.tenantId").exists());
        postAs(admin, "/api/leases", leaseJson(unit, tenantId, today, today.plusYears(1)).replace("\"dueDay\":5", "\"dueDay\":31"))
                .andExpect(jsonPath("$.fields.dueDay").exists());
    }

    @Test
    void activatingTakesTheUnitOffThePublicPageAndBlocksOverlaps() throws Exception {
        long second = createLease(today.plusMonths(6), today.plusMonths(18));
        LocalDate end = today.plusYears(1);
        activeLease(today, end);
        getAs(null, "/api/public/listings/" + unit).andExpect(status().isNotFound());
        getAs(admin, "/api/units/" + unit).andExpect(jsonPath("$.status").value("OCCUPIED"));
        postAs(admin, "/api/leases/" + second + "/activate", null).andExpect(status().isConflict())
                .andExpect(jsonPath("$.message", containsString("already has a lease until " + end.getDayOfMonth() + " ")));
        // The last day still belongs to the first lease. The next day is free.
        postAs(admin, "/api/leases", leaseJson(unit, tenantId, end, end.plusYears(1))).andExpect(status().isConflict());
        activeLease(end.plusDays(1), end.plusYears(1));
    }

    @Test
    void twoOverlappingLeasesActivatedTogetherGiveOnlyOneActiveLease() throws Exception {
        for (int round = 0; round < 5; round++) {
            LocalDate start = today.plusYears(round * 2L);
            long first = createLease(start, start.plusYears(1));
            long second = createLease(start.plusMonths(1), start.plusYears(1));
            List<Callable<Integer>> calls = List.of(first, second).stream()
                    .map(id -> (Callable<Integer>) () -> postAs(admin, "/api/leases/" + id + "/activate", null)
                            .andReturn().getResponse().getStatus()).toList();
            try (var pool = new Pool()) {
                List<Integer> results = new java.util.ArrayList<>();
                for (Future<Integer> f : pool.executor.invokeAll(calls)) {
                    results.add(f.get());
                }
                assertThat(results).containsExactlyInAnyOrder(200, 409);
            }
        }
        assertThat(count("select count(*) from leases where status = 'ACTIVE'")).isEqualTo(5);
    }

    @Test
    void theDailyJobEndsFinishedLeasesOnce() throws Exception {
        long lease = activeLease(today.minusYears(1), today);
        leaseService.endFinished();
        getAs(admin, "/api/leases/" + lease).andExpect(jsonPath("$.status").value("ACTIVE"));

        jdbc.update("update leases set end_date = ?", today.minusDays(1).toString());
        leaseService.endFinished();
        leaseService.endFinished();
        getAs(admin, "/api/leases/" + lease).andExpect(jsonPath("$.status").value("ENDED"));
        getAs(admin, "/api/units/" + unit).andExpect(jsonPath("$.status").value("UNLISTED"));
    }

    @Test
    void endingEarlyKeepsTheLeaseActiveUntilItsLastDay() throws Exception {
        long lease = activeLease(today.minusMonths(2), today.plusMonths(10));
        terminate(admin, lease, today.plusYears(2)).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.lastDay").exists());
        terminate(admin, lease, today.plusDays(10)).andExpect(jsonPath("$.status").value("ACTIVE"))
                .andExpect(jsonPath("$.endDate").value(today.plusDays(10).toString()));
        postAs(admin, "/api/leases/" + lease + "/renew", null).andExpect(status().isUnprocessableContent());

        jdbc.update("update leases set end_date = ?", today.minusDays(1).toString());
        leaseService.endFinished();
        getAs(admin, "/api/leases/" + lease).andExpect(jsonPath("$.status").value("TERMINATED"));
        getAs(admin, "/api/units/" + unit).andExpect(jsonPath("$.status").value("UNLISTED"));
        terminate(admin, lease, today).andExpect(status().isConflict());

        long past = activeLease(today, today.plusYears(1));
        jdbc.update("update leases set start_date = ? where id = ?", today.minusDays(30).toString(), past);
        terminate(admin, past, today.minusDays(1)).andExpect(jsonPath("$.status").value("TERMINATED"));
    }

    @Test
    void aRenewalFollowsTheOldLeaseAndTakesOverTheDeposit() throws Exception {
        long lease = activeLease(today.minusMonths(11), today.minusMonths(11).plusYears(1).minusDays(1));
        createRecord(lease, "MOVE_IN");
        addDeduction(admin, lease, "10000", null).andExpect(status().isCreated());
        LocalDate next = today.minusMonths(11).plusYears(1);
        ResultActions renewed = postAs(admin, "/api/leases/" + lease + "/renew", null).andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("DRAFT"))
                .andExpect(jsonPath("$.startDate").value(next.toString()))
                .andExpect(jsonPath("$.endDate").value(next.plusYears(1).minusDays(1).toString()))
                .andExpect(jsonPath("$.deposit").value(80000.0)).andExpect(jsonPath("$.clauses", hasSize(2)));
        long renewal = idOf(renewed);
        postAs(admin, "/api/leases/" + lease + "/renew", null).andExpect(status().isConflict());

        putAs(admin, "/api/leases/" + renewal, leaseJson(unit, tenantId, next, next.plusYears(1))
                .replace("\"rent\":45000", "\"rent\":50000")).andExpect(status().isOk());
        postAs(admin, "/api/leases/" + renewal + "/activate", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.started").value(false));
        assertThat(jdbc.queryForList("select concat(old_value, '>', new_value) from audit_logs where action = 'RENT_CHANGED'",
                String.class)).containsExactly("45000.00>50000.00");

        addDeduction(admin, lease, "1", null).andExpect(status().isUnprocessableContent());
        terminate(admin, lease, today).andExpect(status().isUnprocessableContent());
        getAs(admin, "/api/leases/" + renewal + "/inspections").andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].leaseId").value(lease));

        // The old lease ends, but the unit stays occupied because the renewal is active.
        jdbc.update("update leases set end_date = ? where id = ?", today.minusDays(1).toString(), lease);
        leaseService.endFinished();
        getAs(admin, "/api/units/" + unit).andExpect(jsonPath("$.status").value("OCCUPIED"));

        // Cancelling the renewal before it starts frees the old lease and the unit.
        postAs(admin, "/api/leases/" + renewal + "/terminate", "{\"reason\":\"Changed plans\"}")
                .andExpect(jsonPath("$.status").value("TERMINATED"));
        getAs(admin, "/api/units/" + unit).andExpect(jsonPath("$.status").value("UNLISTED"));
        addDeduction(admin, lease, "1", null).andExpect(status().isCreated());
    }

    @Test
    void aConditionRecordLocksWhenTheTenantAcknowledgesIt() throws Exception {
        long draft = createLease(today.plusYears(3), today.plusYears(4));
        postAs(admin, "/api/leases/" + draft + "/inspections", recordJson("MOVE_IN")).andExpect(status().isUnprocessableContent());
        long lease = activeLease(today, today.plusYears(1));
        long record = createRecord(lease, "MOVE_IN");
        postAs(admin, "/api/leases/" + lease + "/inspections", recordJson("MOVE_IN")).andExpect(status().isConflict());
        long room = jdbc.queryForObject("select id from inspection_items", Long.class);
        long photo = idOf(addRoomPhoto(admin, record, room).andExpect(status().isCreated()));
        String file = "/api/files/" + jdbc.queryForObject("select file_id from inspection_photos", Long.class);

        // The tenant of the lease can open the photo, another tenant and another company cannot.
        getAs(tenant, file).andExpect(status().isOk());
        getAs(join(admin, "o@alpha.lk", "TENANT"), file).andExpect(status().isNotFound());
        getAs(signUp("beta"), file).andExpect(status().isNotFound());

        // Changing the notes keeps the room and its photo. Removing the room removes the photo.
        putAs(admin, "/api/inspections/" + record, """
                {"items":[{"room":"Bathroom","note":"New"},{"id":%d,"room":"Kitchen","note":"Sink replaced"}]}"""
                .formatted(room)).andExpect(jsonPath("$.items[1].photos[0].id").value(photo));
        putAs(admin, "/api/inspections/" + record, "{\"items\":[{\"id\":999999,\"room\":\"X\",\"note\":\"Y\"}]}")
                .andExpect(status().isNotFound());

        acknowledge(tenant, record, false, null).andExpect(status().isBadRequest());
        acknowledge(tenant, record, false, "The tap leaks").andExpect(jsonPath("$.acknowledgedAt").isEmpty());
        acknowledge(admin, record, true, null).andExpect(status().isForbidden());
        acknowledge(tenant, record, true, null).andExpect(jsonPath("$.acknowledgedAt").isNotEmpty())
                .andExpect(jsonPath("$.tenantComment").value("The tap leaks"));
        acknowledge(tenant, record, false, "Changed").andExpect(status().isUnprocessableContent());
        putAs(admin, "/api/inspections/" + record, recordJson("MOVE_IN")).andExpect(status().isUnprocessableContent());
        deleteAs(admin, "/api/inspections/" + record + "/photos/" + photo).andExpect(status().isUnprocessableContent());
        addRoomPhoto(admin, record, room).andExpect(status().isUnprocessableContent());
    }

    @Test
    void removingARoomRemovesItsPhotos() throws Exception {
        long record = createRecord(activeLease(today, today.plusYears(1)), "MOVE_OUT");
        addRoomPhoto(admin, record, jdbc.queryForObject("select id from inspection_items", Long.class));
        putAs(admin, "/api/inspections/" + record, recordJson("MOVE_OUT")).andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1))).andExpect(jsonPath("$.items[0].photos", hasSize(0)));
        assertThat(count("select count(*) from files")).isZero();
        assertThat(uploads).isEmptyDirectory();
    }

    @Test
    void deductionsCannotBeMoreThanTheDeposit() throws Exception {
        long lease = activeLease(today, today.plusYears(1));
        addDeduction(admin, lease, "0", null).andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.amount").exists());
        addDeduction(admin, lease, "60000", jpeg()).andExpect(status().isCreated())
                .andExpect(jsonPath("$.left").value(30000.0)).andExpect(jsonPath("$.items[0].createdBy").value("Nimal Perera"));
        addDeduction(admin, lease, "30000.01", jpeg()).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message", containsString("Rs. 30,000 of the deposit")));
        // The refused photo is not kept.
        assertThat(count("select count(*) from files")).isEqualTo(1);
        addDeduction(admin, lease, "30000", null).andExpect(jsonPath("$.left").value(0.0));

        String file = "/api/files/" + jdbc.queryForObject("select id from files", Long.class);
        getAs(tenant, file).andExpect(status().isOk());
        getAs(tenant, "/api/leases/" + lease + "/deductions").andExpect(jsonPath("$.items", hasSize(2)));
        long first = jdbc.queryForObject("select min(id) from deposit_deductions", Long.class);
        deleteAs(admin, "/api/deductions/" + first).andExpect(status().isNoContent());
        getAs(admin, "/api/leases/" + lease + "/deductions").andExpect(jsonPath("$.left").value(60000.0));
        getAs(admin, file).andExpect(status().isNotFound());
        getAs(admin, "/api/audit-logs").andExpect(jsonPath("$.items[0].action").value("DEDUCTION_REMOVED"))
                .andExpect(jsonPath("$.items[0].oldValue").value("60000.00"));
    }

    @Test
    void staffMarkTheDepositAsReceivedAndCanUndoIt() throws Exception {
        long lease = createLease(today, today.plusYears(1));
        String path = "/api/leases/" + lease;
        receiveDeposit(admin, lease, today, "CASH").andExpect(status().isUnprocessableContent());
        postAs(admin, path + "/activate", null).andExpect(status().isOk());
        getAs(tenant, path + "/deductions").andExpect(jsonPath("$.receivedOn").isEmpty());

        receiveDeposit(admin, lease, today.plusDays(1), "CASH").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.receivedOn").exists());
        putAs(admin, path + "/deposit-received", "{}").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fields.receivedOn").exists()).andExpect(jsonPath("$.fields.method").exists());
        String day = today.minusDays(2).toString();
        receiveDeposit(admin, lease, today.minusDays(2), "BANK_TRANSFER").andExpect(status().isOk())
                .andExpect(jsonPath("$.receivedOn").value(day)).andExpect(jsonPath("$.left").value(90000.0));
        receiveDeposit(admin, lease, today, "CASH").andExpect(status().isConflict());
        getAs(tenant, path + "/deductions").andExpect(jsonPath("$.receivedOn").value(day))
                .andExpect(jsonPath("$.method").value("BANK_TRANSFER"));
        // It is not a payment, so it is never income.
        assertThat(count("select count(*) from payments")).isZero();

        deleteAs(admin, path + "/deposit-received").andExpect(status().isOk())
                .andExpect(jsonPath("$.receivedOn").isEmpty()).andExpect(jsonPath("$.method").isEmpty());
        deleteAs(admin, path + "/deposit-received").andExpect(status().isOk());
        getAs(admin, "/api/audit-logs").andExpect(jsonPath("$.items", hasSize(2)))
                .andExpect(jsonPath("$.items[0].action").value("DEPOSIT_RECEIVED_UNDONE"))
                .andExpect(jsonPath("$.items[0].oldValue").value("90000.00"))
                .andExpect(jsonPath("$.items[1].action").value("DEPOSIT_RECEIVED"))
                .andExpect(jsonPath("$.items[1].newValue").value("90000.00"));
    }

    @Test
    void aLeaseWithoutADepositHasNothingToReceive() throws Exception {
        long lease = activeLease(today, today.plusYears(1));
        jdbc.update("update leases set deposit = 0 where id = ?", lease);
        receiveDeposit(admin, lease, today, "CASH").andExpect(status().isUnprocessableContent());
    }

    @Test
    void aRenewalKeepsTheReceivedDayUnlessThereIsMoreToPay() throws Exception {
        LocalDate start = today.minusMonths(11);
        LocalDate next = start.plusYears(1);
        long lease = activeLease(start, next.minusDays(1));
        receiveDeposit(admin, lease, start, "CASH").andExpect(status().isOk());

        long same = idOf(postAs(admin, "/api/leases/" + lease + "/renew", null));
        postAs(admin, "/api/leases/" + same + "/activate", null).andExpect(status().isOk());
        getAs(tenant, "/api/leases/" + same + "/deductions").andExpect(jsonPath("$.receivedOn").value(start.toString()))
                .andExpect(jsonPath("$.method").value("CASH"));
        // The deposit now belongs to the new lease.
        deleteAs(admin, "/api/leases/" + lease + "/deposit-received").andExpect(status().isUnprocessableContent());
        postAs(admin, "/api/leases/" + same + "/terminate", "{\"reason\":\"Changed plans\"}").andExpect(status().isOk());

        long higher = idOf(postAs(admin, "/api/leases/" + lease + "/renew", null));
        putAs(admin, "/api/leases/" + higher, leaseJson(unit, tenantId, next, next.plusYears(1))
                .replace("\"deposit\":90000", "\"deposit\":100000")).andExpect(status().isOk());
        postAs(admin, "/api/leases/" + higher + "/activate", null).andExpect(status().isOk());
        getAs(admin, "/api/leases/" + higher + "/deductions").andExpect(jsonPath("$.receivedOn").isEmpty());
        receiveDeposit(admin, higher, today, "CASH").andExpect(status().isOk());
    }

    @Test
    void twoDeductionsAtTheSameMomentCannotPassTheDeposit() throws Exception {
        long lease = activeLease(today, today.plusYears(1));
        Callable<Integer> call = () -> addDeduction(admin, lease, "50000", null).andReturn().getResponse().getStatus();
        try (var pool = new Pool()) {
            List<Integer> results = new java.util.ArrayList<>();
            for (Future<Integer> f : pool.executor.invokeAll(List.of(call, call, call))) {
                results.add(f.get());
            }
            assertThat(results).containsExactlyInAnyOrder(201, 422, 422);
        }
    }

    /** These tests have no PayHere settings. */
    @Test
    void onlinePaymentIsOffWithoutPayHereSettings() throws Exception {
        activeLease(today.withDayOfMonth(1), today.plusYears(1));
        String path = "/api/invoices/" + jdbc.queryForObject("select id from invoices", Long.class);
        getAs(tenant, path).andExpect(jsonPath("$.onlinePayment").value(false));
        postAs(tenant, path + "/payments/online", "{\"amount\":1000}").andExpect(status().isUnprocessableEntity());
        postAs(null, "/api/public/payments/payhere/notify?order_id=x", null).andExpect(status().isForbidden());
    }

    /** Java 17 cannot close an ExecutorService by itself. */
    private static class Pool implements AutoCloseable {
        final ExecutorService executor = Executors.newFixedThreadPool(3);

        @Override
        public void close() {
            executor.shutdownNow();
        }
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }

    private static String leaseJson(long unit, long tenant, LocalDate start, LocalDate end) {
        return """
                {"unitId":%d,"tenantId":%d,"startDate":"%s","endDate":"%s","rent":45000,"deposit":90000,"dueDay":5,
                 "lateFee":1000,"lateGraceDays":3,"occupants":2,"clauses":["Pay on time.","No smoking inside."]}"""
                .formatted(unit, tenant, start, end);
    }

    private long createLease(LocalDate start, LocalDate end) throws Exception {
        return idOf(postAs(admin, "/api/leases", leaseJson(unit, tenantId, start, end)).andExpect(status().isCreated()));
    }

    private long activeLease(LocalDate start, LocalDate end) throws Exception {
        long id = createLease(start, end);
        postAs(admin, "/api/leases/" + id + "/activate", null).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
        return id;
    }

    private ResultActions terminate(MockHttpSession session, long lease, LocalDate lastDay) throws Exception {
        return postAs(session, "/api/leases/" + lease + "/terminate",
                "{\"lastDay\":\"%s\",\"reason\":\"Moving away\"}".formatted(lastDay));
    }

    private static String recordJson(String type) {
        return "{\"type\":\"%s\",\"items\":[{\"room\":\"Kitchen\",\"note\":\"Clean\"}]}".formatted(type);
    }

    private long createRecord(long lease, String type) throws Exception {
        return idOf(postAs(admin, "/api/leases/" + lease + "/inspections", recordJson(type)).andExpect(status().isCreated()));
    }

    private ResultActions acknowledge(MockHttpSession session, long record, boolean yes, String comment) throws Exception {
        return postAs(session, "/api/inspections/" + record + "/acknowledge", "{\"acknowledged\":%s,\"comment\":%s}"
                .formatted(yes, comment == null ? "null" : "\"" + comment + "\""));
    }

    private ResultActions addRoomPhoto(MockHttpSession session, long record, long room) throws Exception {
        return send(multipart("/api/inspections/" + record + "/photos").file(photo(jpeg()))
                .param("itemId", String.valueOf(room)), session, null);
    }

    private ResultActions receiveDeposit(MockHttpSession session, long lease, LocalDate day, String method)
            throws Exception {
        return putAs(session, "/api/leases/" + lease + "/deposit-received",
                "{\"receivedOn\":\"%s\",\"method\":\"%s\"}".formatted(day, method));
    }

    private ResultActions addDeduction(MockHttpSession session, long lease, String amount, byte[] photo) throws Exception {
        MockMultipartHttpServletRequestBuilder request = multipart("/api/leases/" + lease + "/deductions");
        if (photo != null) {
            request.file(photo(photo));
        }
        request.param("amount", amount).param("reason", "Broken window");
        return send(request, session, null);
    }

    private static MockMultipartFile photo(byte[] content) {
        return new MockMultipartFile("file", "photo.jpg", "image/jpeg", content);
    }
}
