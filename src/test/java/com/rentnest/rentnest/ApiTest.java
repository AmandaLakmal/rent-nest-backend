package com.rentnest.rentnest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

import com.rentnest.rentnest.integration.mail.MailSender;
import com.jayway.jsonpath.JsonPath;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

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
        jdbc.update("delete from user_tokens");
        jdbc.update("delete from users");
        jdbc.update("delete from companies");
        mail.sent.clear();
        ThreadLocalRandom random = ThreadLocalRandom.current();
        address = "10.%d.%d.%d".formatted(random.nextInt(256), random.nextInt(256), random.nextInt(256));
    }

    ResultActions send(MockHttpServletRequestBuilder request, MockHttpSession session, String json) throws Exception {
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
