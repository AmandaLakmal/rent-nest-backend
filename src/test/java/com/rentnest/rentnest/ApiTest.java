package com.rentnest.rentnest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.rentnest.rentnest.integration.mail.MailSender;
import com.jayway.jsonpath.JsonPath;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;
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
import org.springframework.mock.web.MockMultipartFile;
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

    record Email(String to, String subject, String text) {
        String token() {
            return text.replaceAll("(?s).*#token=(\\S+).*", "$1");
        }
    }

    @TestConfiguration
    static class Mail {
        final BlockingQueue<Email> sent = new LinkedBlockingQueue<>();
        volatile boolean down;

        @Bean
        @Primary
        MailSender testMailSender() {
            return (to, subject, text) -> {
                if (down) {
                    throw new IllegalStateException("The mail server is down");
                }
                sent.add(new Email(to, subject, text));
            };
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
        for (String table : List.of("audit_logs", "notifications", "ai_usage", "repair_suggestions", "maintenance_history",
                "maintenance_photos", "maintenance_requests", "utility_shares", "utility_bills", "payments", "invoice_lines", "invoices",
                "deposit_deductions", "inspection_photos", "inspection_items",
                "inspections", "lease_clauses", "leases", "enquiries", "unit_photos", "files", "units", "property_managers",
                "properties", "user_tours", "user_tokens", "users", "companies")) {
            jdbc.update("delete from " + table);
        }
        mail.sent.clear();
        mail.down = false;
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
        return propertyJson(landlordId, "Nugegoda", "COLOMBO");
    }

    static String propertyJson(long landlordId, String area, String district) {
        return """
                {"name":"Lake House","address":"12 Secret Lane, %s","area":"%s","district":"%s","landlordId":%d}"""
                .formatted(area, area, district, landlordId);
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

    /** Creates and activates a lease with a rent of Rs. 50,000, due on the 5th, with a late fee of Rs. 1,000. */
    long rentOut(MockHttpSession staff, long unit, long tenant, LocalDate start, LocalDate end, int occupants)
            throws Exception {
        long id = idOf(postAs(staff, "/api/leases", """
                {"unitId":%d,"tenantId":%d,"startDate":"%s","endDate":"%s","rent":50000,"deposit":0,"dueDay":5,
                 "lateFee":1000,"lateGraceDays":0,"occupants":%d,"clauses":[]}"""
                .formatted(unit, tenant, start, end, occupants)));
        assertThat(postAs(staff, "/api/leases/" + id + "/activate", null).andReturn().getResponse().getStatus())
                .isEqualTo(200);
        return id;
    }

    static byte[] jpeg() throws Exception {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        ImageIO.write(new BufferedImage(40, 30, BufferedImage.TYPE_INT_RGB), "jpg", output);
        return output.toByteArray();
    }

    ResultActions upload(MockHttpSession session, String path, byte[] file) throws Exception {
        return send(multipart(path).file(new MockMultipartFile("file", "photo.jpg", "image/jpeg", file)), session, null);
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
                "{\"fullName\":\"Kamala Silva\",\"email\":\"%s\",\"role\":\"%s\",\"sendBy\":\"EMAIL\"}".formatted(email, role)).andReturn();
        assertThat(result.getResponse().getStatus()).isEqualTo(201);
        return ((Number) JsonPath.read(result.getResponse().getContentAsString(), "$.user.id")).longValue();
    }

    static MockHttpSession sessionOf(MvcResult result) {
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    /** Makes the same call three times at the same moment. */
    static <T> List<T> together(Callable<T> call) throws Exception {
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
