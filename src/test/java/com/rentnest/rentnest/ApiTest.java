package com.rentnest.rentnest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.rentnest.rentnest.integration.mail.MailSender;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.AbstractMockHttpServletRequestBuilder;

/** Base for tests that send real requests through security, services and MySQL. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ApiTest.Mail.class)
abstract class ApiTest {
    static final String PASSWORD = "correct horse";

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired Mail mail;

    /** Each test has its own address, so the rate limits of one test do not affect another. */
    private String address;

    record Email(String to, String text) {
        String token() {
            return text.replaceAll("(?s).*#token=(\\S+).*", "$1");
        }
    }

    @TestConfiguration
    static class Mail {
        final BlockingQueue<Email> sent = new LinkedBlockingQueue<>();

        @Bean
        @Primary
        MailSender testMailSender() {
            return (to, subject, text) -> sent.add(new Email(to, text));
        }

        Email next() throws InterruptedException {
            Email email = sent.poll(5, TimeUnit.SECONDS);
            assertThat(email).as("an email was sent").isNotNull();
            return email;
        }
    }

    @BeforeEach
    void cleanDatabase() {
        assertThat(jdbc.queryForObject("select database()", String.class)).endsWith("_test");
        jdbc.update("update leases set renewed_from_id = null");
        for (String table : List.of("audit_logs", "payments", "invoice_lines", "invoices",
                "deposit_deductions", "inspection_photos", "inspection_items",
                "inspections", "lease_clauses", "leases", "enquiries", "unit_photos", "files", "units", "property_managers",
                "properties", "user_tours", "user_tokens", "users", "companies")) {
            jdbc.update("delete from " + table);
        }
        mail.sent.clear();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        address = "10.%d.%d.%d".formatted(random.nextInt(256), random.nextInt(256), random.nextInt(256));
    }

    ResultActions send(AbstractMockHttpServletRequestBuilder<?> request, MockHttpSession session, String json) throws Exception {
        if (session != null) {
            request.session(session);
        }
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request.with(csrf()).with(r -> {
            r.setRemoteAddr(address);
            return r;
        }));
    }

    ResultActions getAs(MockHttpSession session, String path) throws Exception {
        return send(get(path), session, null);
    }

    ResultActions postAs(MockHttpSession session, String path, String json) throws Exception {
        return send(post(path), session, json);
    }

    ResultActions putAs(MockHttpSession session, String path, String json) throws Exception {
        return send(put(path), session, json);
    }

    ResultActions deleteAs(MockHttpSession session, String path) throws Exception {
        return send(delete(path), session, null);
    }

    static long idOf(ResultActions actions) throws Exception {
        return ((Number) JsonPath.read(actions.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    /** Creates a user, accepts the invite and returns the new user's session. */
    MockHttpSession join(MockHttpSession admin, String email, String role) throws Exception {
        createUser(admin, email, role);
        postAs(null, "/api/auth/accept-invite", tokenJson(mail.next().token(), PASSWORD));
        return login(email, PASSWORD);
    }

    long userId(String email) {
        return jdbc.queryForObject("select id from users where email = ?", Long.class, email);
    }

    static String propertyJson(long landlordId) {
        return """
                {"name":"Lake House","address":"12 Secret Lane, Nugegoda","area":"Nugegoda","landlordId":%d}"""
                .formatted(landlordId);
    }

    long createProperty(MockHttpSession session, long landlordId) throws Exception {
        return idOf(postAs(session, "/api/properties", propertyJson(landlordId)));
    }

    static String unitJson(String rent, String status) {
        return """
                {"name":"Annexe A","type":"ANNEXE","bedrooms":1,"bathrooms":1,"monthlyRent":%s,"status":"%s"}"""
                .formatted(rent, status);
    }

    long createUnit(MockHttpSession session, long propertyId, String rent, String status) throws Exception {
        return idOf(postAs(session, "/api/properties/" + propertyId + "/units", unitJson(rent, status)));
    }

    static String signUpJson(String subdomain, String email) {
        return """
                {"companyName":"Company %s","subdomain":"%s","fullName":"Nimal Perera","email":"%s","password":"%s"}"""
                .formatted(subdomain, subdomain, email, PASSWORD);
    }

    /** Creates a company and returns its admin's session. */
    MockHttpSession signUp(String subdomain) throws Exception {
        MvcResult result = postAs(null, "/api/public/companies", signUpJson(subdomain, "admin@" + subdomain + ".lk"))
                .andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(201);
        return sessionOf(result);
    }

    static String loginJson(String email, String password) {
        return "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password);
    }

    MockHttpSession login(String email, String password) throws Exception {
        MvcResult result = postAs(null, "/api/auth/login", loginJson(email, password)).andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(200);
        return sessionOf(result);
    }

    static String tokenJson(String token, String password) {
        return "{\"token\":\"%s\",\"password\":\"%s\"}".formatted(token, password);
    }

    long createUser(MockHttpSession admin, String email, String role) throws Exception {
        MvcResult result = postAs(admin, "/api/users",
                "{\"fullName\":\"Kamala Silva\",\"email\":\"%s\",\"role\":\"%s\"}".formatted(email, role)).andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(201);
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.id")).longValue();
    }

    static MockHttpSession sessionOf(MvcResult result) {
        return (MockHttpSession) result.getRequest().getSession(false);
    }
}
