package com.rentnest.rentnest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.ResultActions;

class MaintenanceTests extends ApiTest {
    @TempDir
    static Path uploads;

    private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Colombo"));
    private MockHttpSession admin;
    private MockHttpSession tenant;
    private MockHttpSession worker;
    private long workerId;
    private long property;
    private long unit;

    @DynamicPropertySource
    static void settings(DynamicPropertyRegistry registry) {
        registry.add("rentnest.upload-dir", () -> uploads.toString());
    }

    @BeforeEach
    void company() throws Exception {
        admin = signUp("alpha");
        tenant = join(admin, "t@alpha.lk", "TENANT");
        worker = join(admin, "w@alpha.lk", "WORKER");
        workerId = userId("w@alpha.lk");
        property = createProperty(admin, userId("admin@alpha.lk"));
        unit = createUnit(admin, property, "50000", "AVAILABLE");
        rentOut(admin, unit, userId("t@alpha.lk"), today.minusMonths(1), today.plusYears(1), 2);
    }

    @Test
    void companyBCannotReachARepairOfCompanyA() throws Exception {
        long id = report(tenant);
        String photo = JsonPath.read(upload(tenant, path(id, "photos"), jpeg()).andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString(), "$.url");
        MockHttpSession b = signUp("beta");
        long unitB = createUnit(b, createProperty(b, userId("admin@beta.lk")), "1", "AVAILABLE");
        for (MockHttpSession other : List.of(b, join(b, "t@beta.lk", "TENANT"), join(b, "w@beta.lk", "WORKER"))) {
            getAs(other, "/api/maintenance?filter=ALL").andExpect(jsonPath("$.items", hasSize(0)));
            getAs(other, path(id, "")).andExpect(status().isNotFound());
            move(other, id, "CLOSED", "x").andExpect(status().isNotFound());
            upload(other, path(id, "photos"), jpeg()).andExpect(status().isNotFound());
            getAs(other, photo).andExpect(status().isNotFound());
        }
        assign(b, id, userId("w@beta.lk")).andExpect(status().isNotFound());
        putAs(b, path(id, ""), "{\"urgency\":\"LOW\"}").andExpect(status().isNotFound());
        postAs(b, "/api/maintenance", reportJson(unit)).andExpect(jsonPath("$.fields.unitId").exists());
        getAs(b, "/api/maintenance/options").andExpect(jsonPath("$.units[0].id").value(unitB))
                .andExpect(jsonPath("$.units", hasSize(1))).andExpect(jsonPath("$.workers", hasSize(1)));
        // A worker of another company cannot be given the job.
        assign(admin, id, userId("w@beta.lk")).andExpect(jsonPath("$.fields.workerId").exists());
        getAs(admin, photo).andExpect(status().isOk());
    }

    @Test
    void aRepairGoesFromReportedToClosed() throws Exception {
        long id = report(tenant);
        getAs(admin, "/api/maintenance?filter=NEW").andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].urgency").value("MEDIUM"));
        getAs(worker, path(id, "")).andExpect(status().isNotFound());

        assign(admin, id, workerId).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ASSIGNED"));
        getAs(worker, "/api/maintenance?filter=WORKING").andExpect(jsonPath("$.items", hasSize(1)));
        move(worker, id, "FIXED", null).andExpect(status().isConflict());
        move(worker, id, "IN_PROGRESS", null).andExpect(status().isOk());
        upload(worker, path(id, "photos"), jpeg()).andExpect(status().isCreated());
        postAs(worker, path(id, "status"), "{\"status\":\"FIXED\",\"cost\":2500.50}").andExpect(status().isOk())
                .andExpect(jsonPath("$.cost").value(2500.5)).andExpect(jsonPath("$.photos[0].stage").value("WORK"));
        move(worker, id, "CLOSED", null).andExpect(status().isForbidden());

        getAs(tenant, path(id, "")).andExpect(jsonPath("$.status").value("FIXED"))
                .andExpect(jsonPath("$.cost").isEmpty()).andExpect(jsonPath("$.worker.fullName").value("Kamala Silva"));
        move(tenant, id, "ASSIGNED", null).andExpect(jsonPath("$.fields.note").exists());
        move(tenant, id, "ASSIGNED", "It still drips").andExpect(status().isOk())
                .andExpect(jsonPath("$.worker.id").value(workerId));
        move(worker, id, "IN_PROGRESS", null).andExpect(status().isOk());
        move(worker, id, "FIXED", null).andExpect(jsonPath("$.cost").value(2500.5));
        move(admin, id, "CLOSED", null).andExpect(status().isOk()).andExpect(jsonPath("$.history", hasSize(8)))
                .andExpect(jsonPath("$.history[4].note").value("It still drips"));
        move(tenant, id, "ASSIGNED", "Again").andExpect(status().isConflict());
        upload(tenant, path(id, "photos"), jpeg()).andExpect(status().isUnprocessableEntity());
        putAs(worker, path(id, ""), "{\"cost\":1}").andExpect(status().isUnprocessableEntity());
        putAs(admin, path(id, ""), "{\"cost\":3000}").andExpect(jsonPath("$.cost").value(3000));
    }

    @Test
    void eachRoleDoesOnlyItsOwnSteps() throws Exception {
        long id = report(tenant);
        assign(tenant, id, workerId).andExpect(status().isForbidden());
        putAs(tenant, path(id, ""), "{\"urgency\":\"LOW\"}").andExpect(status().isForbidden());
        move(tenant, id, "IN_PROGRESS", null).andExpect(status().isForbidden());
        move(tenant, id, "CLOSED", "x").andExpect(status().isForbidden());
        postAs(worker, "/api/maintenance", reportJson(unit)).andExpect(status().isForbidden());
        assign(admin, id, workerId);
        putAs(worker, path(id, ""), "{\"urgency\":\"LOW\"}").andExpect(status().isForbidden());

        // Other tenants and staff of other properties see nothing.
        for (MockHttpSession other : List.of(join(admin, "n@alpha.lk", "TENANT"),
                join(admin, "l@alpha.lk", "LANDLORD"), join(admin, "m@alpha.lk", "PROPERTY_MANAGER"))) {
            getAs(other, path(id, "")).andExpect(status().isNotFound());
            postAs(other, "/api/maintenance", reportJson(unit)).andExpect(jsonPath("$.fields.unitId").exists());
        }
        // A tenant is not chosen as a worker.
        assign(admin, id, userId("t@alpha.lk")).andExpect(jsonPath("$.fields.workerId").exists());
    }

    @Test
    void aJobCanGoToAnotherWorkerWhoThenHasItAlone() throws Exception {
        long id = report(tenant);
        assign(admin, id, workerId);
        move(worker, id, "IN_PROGRESS", null);
        MockHttpSession second = join(admin, "w2@alpha.lk", "WORKER");
        getAs(second, path(id, "")).andExpect(status().isNotFound());
        assign(admin, id, userId("w2@alpha.lk")).andExpect(jsonPath("$.status").value("ASSIGNED"));
        getAs(second, path(id, "")).andExpect(status().isOk());
        getAs(worker, path(id, "")).andExpect(status().isNotFound());
        move(worker, id, "IN_PROGRESS", null).andExpect(status().isNotFound());
    }

    @Test
    void staffCanCloseAReportThatNeedsNoWork() throws Exception {
        long id = report(tenant);
        move(admin, id, "CLOSED", null).andExpect(jsonPath("$.fields.note").exists());
        move(admin, id, "CLOSED", "The power cut was in the whole street").andExpect(status().isOk());
        getAs(tenant, path(id, "")).andExpect(jsonPath("$.history[1].note").value("The power cut was in the whole street"));
        assign(admin, id, workerId).andExpect(status().isConflict());
    }

    @Test
    void urgentWorkIsFirstAndAFormerTenantCannotReport() throws Exception {
        report(tenant);
        long urgent = idOf(postAs(tenant, "/api/maintenance",
                "{\"unitId\":%d,\"title\":\"No power\",\"urgency\":\"URGENT\"}".formatted(unit)));
        getAs(admin, "/api/maintenance").andExpect(jsonPath("$.items[0].id").value(urgent));
        postAs(tenant, "/api/maintenance", "{\"unitId\":%d,\"title\":\" \"}".formatted(unit))
                .andExpect(jsonPath("$.fields.title").exists());

        jdbc.update("update leases set status = 'ENDED'");
        postAs(tenant, "/api/maintenance", reportJson(unit)).andExpect(jsonPath("$.fields.unitId").exists());
        getAs(tenant, "/api/maintenance/options").andExpect(jsonPath("$.units", hasSize(0)));
        getAs(tenant, path(urgent, "")).andExpect(status().isOk());
    }

    @Test
    void aRepairHasAtMostTenPhotosOfTheProblem() throws Exception {
        long id = report(tenant);
        for (int i = 0; i < 10; i++) {
            upload(tenant, path(id, "photos"), jpeg()).andExpect(status().isCreated());
        }
        upload(tenant, path(id, "photos"), jpeg()).andExpect(status().isUnprocessableEntity());
        assertThat(jdbc.queryForObject("select count(*) from files", Integer.class)).isEqualTo(10);
    }

    private long report(MockHttpSession session) throws Exception {
        return idOf(postAs(session, "/api/maintenance", reportJson(unit)).andExpect(status().isCreated()));
    }

    private static String reportJson(long unit) {
        return "{\"unitId\":%d,\"title\":\"Kitchen tap leaking\"}".formatted(unit);
    }

    private static String path(long id, String part) {
        return "/api/maintenance/" + id + (part.isEmpty() ? "" : "/" + part);
    }

    private ResultActions assign(MockHttpSession session, long id, long worker) throws Exception {
        return postAs(session, path(id, "assign"), "{\"workerId\":" + worker + "}");
    }

    private ResultActions move(MockHttpSession session, long id, String status, String note) throws Exception {
        return postAs(session, path(id, "status"), "{\"status\":\"%s\",\"note\":%s}".formatted(status,
                note == null ? "null" : "\"" + note + "\""));
    }
}
