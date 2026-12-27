package com.rentnest.rentnest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import com.rentnest.rentnest.service.BillingService;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Arrays;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.ResultActions;

class UtilityTests extends ApiTest {
    @Autowired BillingService billing;

    private final LocalDate today = LocalDate.now(ZoneId.of("Asia/Colombo"));
    private final LocalDate month = today.withDayOfMonth(1);
    private MockHttpSession admin;
    private MockHttpSession tenant;
    private long property;
    private long first;
    private long second;

    @BeforeEach
    void company() throws Exception {
        admin = signUp("alpha");
        tenant = join(admin, "t@alpha.lk", "TENANT");
        join(admin, "u@alpha.lk", "TENANT");
        property = createProperty(admin, userId("admin@alpha.lk"));
        first = rentOut(admin, createUnit(admin, property, "50000", "AVAILABLE"), userId("t@alpha.lk"), month,
                month.plusYears(1), 3);
        second = rentOut(admin, createUnit(admin, property, "50000", "AVAILABLE"), userId("u@alpha.lk"), month,
                month.plusYears(1), 2);
    }

    @Test
    void companyBCannotReachSharedBillsOfCompanyA() throws Exception {
        long id = idOf(create(admin, bill("12000", "OCCUPANTS", first, second)).andExpect(status().isCreated()));
        MockHttpSession b = signUp("beta");
        long propertyB = createProperty(b, userId("admin@beta.lk"));
        getAs(b, "/api/utility-bills").andExpect(jsonPath("$.items", hasSize(0)));
        getAs(b, "/api/utility-bills/options?propertyId=" + property + "&period=" + month).andExpect(status().isNotFound());
        postAs(b, "/api/utility-bills/preview", bill("1", "EQUAL", first)).andExpect(status().isNotFound());
        create(b, bill("1", "EQUAL", first)).andExpect(status().isNotFound());
        create(b, bill("1", "EQUAL", first).replace("\"propertyId\":" + property, "\"propertyId\":" + propertyB))
                .andExpect(jsonPath("$.fields.shares").exists());
        deleteAs(b, "/api/utility-bills/" + id).andExpect(status().isNotFound());
        getAs(tenant, "/api/utility-bills").andExpect(status().isForbidden());
        MockHttpSession landlord = join(admin, "l@alpha.lk", "LANDLORD");
        deleteAs(landlord, "/api/utility-bills/" + id).andExpect(status().isNotFound());
        getAs(admin, "/api/utility-bills").andExpect(jsonPath("$.items", hasSize(1)));
    }

    @Test
    void twelveThousandBetweenThreeAndTwoPeople() throws Exception {
        getAs(admin, "/api/utility-bills/options?propertyId=" + property + "&period=" + today)
                .andExpect(jsonPath("$", hasSize(2))).andExpect(jsonPath("$[0].occupants").value(3));
        postAs(admin, "/api/utility-bills/preview", bill("12000", "OCCUPANTS", first, second)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].amount").value(7200.0)).andExpect(jsonPath("$[1].amount").value(4800.0));
        assertThat(count("select count(*) from utility_bills")).as("a preview saves nothing").isZero();

        create(admin, bill("12000", "OCCUPANTS", first, second)).andExpect(status().isCreated());
        getAs(tenant, "/api/invoices/" + invoice(first)).andExpect(jsonPath("$.bill.total").value(57200.0))
                .andExpect(jsonPath("$.lines[1].type").value("UTILITY"))
                .andExpect(jsonPath("$.lines[1].description", containsString("share of Rs. 12,000")));
    }

    @Test
    void sharesAlwaysAddUpToTheBill() throws Exception {
        postAs(admin, "/api/utility-bills/preview", bill("100.01", "EQUAL", first, second))
                .andExpect(jsonPath("$[0].amount").value(50.0)).andExpect(jsonPath("$[1].amount").value(50.01));
        percent("33.33", "66.67").andExpect(jsonPath("$[0].amount").value(3333.0))
                .andExpect(jsonPath("$[1].amount").value(6667.0));
        percent("33.33", "66.66").andExpect(jsonPath("$.fields.shares").value(containsString("99.99")));
        postAs(admin, "/api/utility-bills/preview", bill("10", "PERCENTAGE", first)).andExpect(status().isBadRequest());
        postAs(admin, "/api/utility-bills/preview", bill("10", "EQUAL", first, first)).andExpect(status().isBadRequest());
        postAs(admin, "/api/utility-bills/preview", bill("10", "EQUAL")).andExpect(jsonPath("$.fields.shares").exists());
        postAs(admin, "/api/utility-bills/preview", bill("10", "EQUAL", first).replace(month.toString(),
                month.plusMonths(1).toString())).andExpect(jsonPath("$.fields.period").exists());
    }

    @Test
    void theSameBillTwiceIsRefusedEvenAtTheSameMoment() throws Exception {
        assertThat(together(this::createStatus)).containsExactlyInAnyOrder(201, 409, 409);
        create(admin, bill("9000", "EQUAL", first).replace("ELECTRICITY", "WATER")).andExpect(status().isCreated());
    }

    @Test
    void aShareWaitsForTheNextBillWhenThisOneIsPastItsDueDate() throws Exception {
        jdbc.update("update invoices set due_date = ?", today.minusDays(1));
        create(admin, bill("12000", "OCCUPANTS", first, second)).andExpect(jsonPath("$.shares[0].invoiceId").isEmpty());
        assertThat(count("select count(*) from invoice_lines where type = 'UTILITY'")).isZero();
        billing.createInvoices(month.plusMonths(1));
        billing.createInvoices(month.plusMonths(1));
        assertThat(jdbc.queryForObject("select n.amount from invoice_lines n join invoices i on i.id = n.invoice_id"
                + " where n.type = 'UTILITY' and i.lease_id = ? and i.period = ?", String.class, first,
                month.plusMonths(1))).isEqualTo("7200.00");
    }

    @Test
    void withNoNextBillItGoesOnThePaidLastOneWithTimeToPay() throws Exception {
        pay(invoice(first));
        jdbc.update("update invoices set due_date = ?", today.minusDays(1));
        jdbc.update("update leases set end_date = ? where id = ?", today, first);
        create(admin, bill("5000", "EQUAL", first)).andExpect(jsonPath("$.shares[0].invoiceId").value(invoice(first)));
        getAs(tenant, "/api/invoices/" + invoice(first)).andExpect(jsonPath("$.bill.balance").value(5000.0))
                .andExpect(jsonPath("$.bill.late").value(false))
                .andExpect(jsonPath("$.bill.dueDate").value(today.plusDays(7).toString()));
    }

    @Test
    void aMistakeCanBeRemovedUntilSomebodyPays() throws Exception {
        long wrong = idOf(create(admin, bill("12000", "OCCUPANTS", first, second)));
        deleteAs(admin, "/api/utility-bills/" + wrong).andExpect(status().isNoContent());
        deleteAs(admin, "/api/utility-bills/" + wrong).andExpect(status().isNotFound());
        getAs(tenant, "/api/invoices/" + invoice(first)).andExpect(jsonPath("$.bill.total").value(50000.0))
                .andExpect(jsonPath("$.lines", hasSize(1)));
        long right = idOf(create(admin, bill("12500", "OCCUPANTS", first, second)).andExpect(status().isCreated()));
        pay(invoice(first));
        deleteAs(admin, "/api/utility-bills/" + right).andExpect(status().isUnprocessableEntity());
    }

    private int createStatus() throws Exception {
        return create(admin, bill("12000", "OCCUPANTS", second, first)).andReturn().getResponse().getStatus();
    }

    private ResultActions create(MockHttpSession session, String json) throws Exception {
        return postAs(session, "/api/utility-bills", json);
    }

    private ResultActions percent(String a, String b) throws Exception {
        return postAs(admin, "/api/utility-bills/preview", """
                {"propertyId":%d,"type":"WATER","period":"%s","amount":10000,"splitMethod":"PERCENTAGE",
                 "shares":[{"leaseId":%d,"percentage":%s},{"leaseId":%d,"percentage":%s}]}"""
                .formatted(property, month, first, a, second, b));
    }

    private String bill(String amount, String method, long... leases) {
        String shares = Arrays.stream(leases).mapToObj(l -> "{\"leaseId\":" + l + "}")
                .collect(Collectors.joining(","));
        return """
                {"propertyId":%d,"type":"ELECTRICITY","period":"%s","amount":%s,"splitMethod":"%s","shares":[%s]}"""
                .formatted(property, month, amount, method, shares);
    }

    private long invoice(long lease) {
        return jdbc.queryForObject("select max(id) from invoices where lease_id = ?", Long.class, lease);
    }

    /** The tenant pays everything that is left, and staff confirm it. */
    private void pay(long invoice) throws Exception {
        String bill = getAs(tenant, "/api/invoices/" + invoice).andReturn().getResponse().getContentAsString();
        var request = multipart("/api/invoices/" + invoice + "/payments/slip")
                .file(new MockMultipartFile("file", "slip.pdf", "application/pdf", "%PDF-1.4".getBytes()));
        request.param("amount", JsonPath.read(bill, "$.bill.balance").toString()).param("paidOn", today.toString());
        String sent = send(request, tenant, null).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString();
        postAs(admin, "/api/payments/" + JsonPath.read(sent, "$.payment.id") + "/confirm", null)
                .andExpect(status().isOk());
    }

    private int count(String sql) {
        return jdbc.queryForObject(sql, Integer.class);
    }
}
