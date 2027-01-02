package com.rentnest.rentnest;

import static org.hamcrest.Matchers.hasSize;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.List;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.ResultActions;

class AccountTests extends ApiTest {

    @Test
    void signUpLogsInAndLogoutEndsTheSession() throws Exception {
        MockHttpSession session = signUp("alpha");
        getAs(session, "/api/auth/me").andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("COMPANY_ADMIN"))
                .andExpect(jsonPath("$.companyName").value("Company alpha"));
        postAs(session, "/api/auth/logout", null).andExpect(status().isNoContent());
        assertThat(session.isInvalid()).isTrue();
    }

    @Test
    void loginGivesANewSession() throws Exception {
        signUp("alpha");
        MockHttpSession before = new MockHttpSession();
        MockHttpSession after = sessionOf(postAs(before, "/api/auth/login", loginJson("ADMIN@alpha.lk ", PASSWORD))
                .andExpect(status().isOk()).andReturn());
        assertThat(before.isInvalid()).isTrue();
        assertThat(after.getId()).isNotEqualTo(before.getId());
    }

    @Test
    void wrongPasswordAndUnknownEmailGiveTheSameAnswer() throws Exception {
        signUp("alpha");
        String wrong = postAs(null, "/api/auth/login", loginJson("admin@alpha.lk", "wrong password"))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        String unknown = postAs(null, "/api/auth/login", loginJson("nobody@alpha.lk", "wrong password"))
                .andExpect(status().isUnauthorized()).andReturn().getResponse().getContentAsString();
        assertThat(unknown).isEqualTo(wrong);
    }

    @Test
    void tooManyLoginAttemptsAreRefused() throws Exception {
        signUp("limited");
        for (int i = 0; i < 10; i++) {
            postAs(null, "/api/auth/login", loginJson("admin@limited.lk", "wrong password"))
                    .andExpect(status().isUnauthorized());
        }
        postAs(null, "/api/auth/login", loginJson("admin@limited.lk", PASSWORD))
                .andExpect(status().isTooManyRequests());
    }

    @Test
    void changesNeedACsrfToken() throws Exception {
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                .content(loginJson("a@b.lk", PASSWORD))).andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"www", "listings", "admin", "api", "alpha"})
    void reservedAndUsedAddressesAreRefused(String subdomain) throws Exception {
        signUp("alpha");
        postAs(null, "/api/public/companies", signUpJson(subdomain, "new@new.lk"))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.subdomain").exists());
    }

    @ParameterizedTest
    @CsvSource({"Nimal Perera,nimal-perera", "José  D'Silva,jose-d-silva", "නිමල් පෙරේරා,landlord", "Admin,admin-2",
            "Wickramasinghe Arachchige Don Nimal,wickramasinghe-arachchig"})
    void aPersonWhoWorksAloneNeedsOnlyAName(String name, String address) throws Exception {
        MockHttpSession session = sessionOf(postAs(null, "/api/public/companies", aloneJson(name, "a@a.lk"))
                .andExpect(status().isCreated()).andReturn());
        getAs(session, "/api/auth/me").andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("COMPANY_ADMIN"))
                .andExpect(jsonPath("$.companyName").value(name))
                .andExpect(jsonPath("$.subdomain").value(address));
    }

    @Test
    void peopleWithTheSameNameGetDifferentAddresses() throws Exception {
        for (int i = 1; i <= 3; i++) {
            postAs(null, "/api/public/companies", aloneJson("Nimal Perera", "nimal" + i + "@a.lk"))
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.subdomain").value(i == 1 ? "nimal-perera" : "nimal-perera-" + i));
        }
    }

    @Test
    void aCompanyNeedsBothANameAndAnAddress() throws Exception {
        String json = signUpJson("alpha", "a@a.lk");
        postAs(null, "/api/public/companies", json.replace("\"companyName\":\"Company alpha\",", ""))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.companyName").exists());
        postAs(null, "/api/public/companies", json.replace("\"subdomain\":\"alpha\",", ""))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.subdomain").exists());
    }

    private static String aloneJson(String name, String email) {
        return "{\"fullName\":\"%s\",\"email\":\"%s\",\"password\":\"%s\"}".formatted(name, email, PASSWORD);
    }

    @Test
    void formErrorsNameEachField() throws Exception {
        postAs(null, "/api/public/companies",
                "{\"companyName\":\"\",\"subdomain\":\"Not OK\",\"fullName\":\"N\",\"email\":\"bad\",\"password\":\"short\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Please check the form"))
                .andExpect(jsonPath("$.fields.companyName").value("Enter your company name"))
                .andExpect(jsonPath("$.fields.subdomain").exists())
                .andExpect(jsonPath("$.fields.email").exists())
                .andExpect(jsonPath("$.fields.password").exists());
    }

    @Test
    void aPasswordLongerThanBcryptAllowsIsRefused() throws Exception {
        postAs(null, "/api/public/companies", signUpJson("alpha", "a@a.lk").replace(PASSWORD, "අ".repeat(30)))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.fields.password").exists());
    }

    @Test
    void anInviteWorksOnce() throws Exception {
        MockHttpSession admin = signUp("alpha");
        createUser(admin, "kamala@alpha.lk", "TENANT");
        Email invite = mail.next();
        assertThat(invite.to()).isEqualTo("kamala@alpha.lk");
        postAs(null, "/api/auth/login", loginJson("kamala@alpha.lk", PASSWORD)).andExpect(status().isUnauthorized());

        // A refused password must not use up the link.
        postAs(null, "/api/auth/accept-invite", tokenJson(invite.token(), "අ".repeat(30)))
                .andExpect(status().isBadRequest());
        postAs(null, "/api/auth/accept-invite", tokenJson(invite.token(), PASSWORD)).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("TENANT"));
        postAs(null, "/api/auth/accept-invite", tokenJson(invite.token(), "another password"))
                .andExpect(status().isUnprocessableContent());
        login("kamala@alpha.lk", PASSWORD);
    }

    @Test
    void aWorkingLinkShowsItsEmailWithoutBeingUsedUp() throws Exception {
        MockHttpSession admin = signUp("alpha");
        createUser(admin, "kamala@alpha.lk", "TENANT");
        String invite = mail.next().token();
        for (int i = 0; i < 2; i++) {
            findLink(invite, "INVITE").andExpect(status().isOk()).andExpect(jsonPath("$.email").value("kamala@alpha.lk"));
        }
        findLink(invite, "PASSWORD_RESET").andExpect(status().isUnprocessableContent());
        findLink("wrong", "INVITE").andExpect(status().isUnprocessableContent());
        postAs(null, "/api/auth/accept-invite", tokenJson(invite, PASSWORD)).andExpect(status().isOk());
        findLink(invite, "INVITE").andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.email").doesNotExist());

        postAs(null, "/api/auth/forgot-password", "{\"email\":\"kamala@alpha.lk\"}").andExpect(status().isNoContent());
        String reset = mail.next().token();
        findLink(reset, "PASSWORD_RESET").andExpect(status().isOk()).andExpect(jsonPath("$.email").value("kamala@alpha.lk"));
        jdbc.update("update user_tokens set expires_at = date_sub(utc_timestamp(), interval 1 second)");
        findLink(reset, "PASSWORD_RESET").andExpect(status().isUnprocessableContent());
    }

    private ResultActions findLink(String token, String type) throws Exception {
        return postAs(null, "/api/auth/link", "{\"token\":\"%s\",\"type\":\"%s\"}".formatted(token, type));
    }

    @Test
    void anExpiredInviteIsRefused() throws Exception {
        createUser(signUp("alpha"), "kamala@alpha.lk", "TENANT");
        String token = mail.next().token();
        // The database clock agrees with the application clock, so times are really stored in UTC.
        assertThat(jdbc.queryForObject("select abs(timestampdiff(second, date_add(utc_timestamp(), interval 7 day),"
                + " expires_at)) from user_tokens", Integer.class)).isLessThan(60);
        jdbc.update("update user_tokens set expires_at = date_sub(utc_timestamp(), interval 1 second)");
        postAs(null, "/api/auth/accept-invite", tokenJson(token, PASSWORD))
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void sendingTheInviteAgainCancelsTheOldLink() throws Exception {
        MockHttpSession admin = signUp("alpha");
        long id = createUser(admin, "kamala@alpha.lk", "TENANT");
        String first = mail.next().token();
        postAs(admin, "/api/users/" + id + "/invite", "{\"sendBy\":\"EMAIL\"}").andExpect(status().isOk())
                .andExpect(jsonPath("$.whatsAppUrl").isEmpty());
        String second = mail.next().token();
        postAs(null, "/api/auth/accept-invite", tokenJson(first, PASSWORD))
                .andExpect(status().isUnprocessableContent());
        postAs(null, "/api/auth/accept-invite", tokenJson(second, PASSWORD)).andExpect(status().isOk());
    }

    @Test
    void aWhatsAppInviteGivesTheAdminAMessageAndSendsNoEmail() throws Exception {
        MockHttpSession admin = signUp("alpha");
        String json = "{\"fullName\":\"Kamala Silva\",\"email\":\"kamala@alpha.lk\",\"phone\":\"%s\",\"role\":\"TENANT\",\"sendBy\":\"WHATSAPP\"}";
        for (String wrong : List.of("", "011 234 5678", "+94 11 234 5678")) {
            postAs(admin, "/api/users", json.formatted(wrong)).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.fields.phone").exists());
        }
        // A refused invite leaves no half-made user behind.
        getAs(admin, "/api/users").andExpect(jsonPath("$.items", hasSize(1)));

        String answer = postAs(admin, "/api/users", json.formatted("077 123 4567")).andExpect(status().isCreated())
                .andExpect(jsonPath("$.user.status").value("INVITED")).andReturn().getResponse().getContentAsString();
        String first = JsonPath.read(answer, "$.whatsAppUrl");
        assertThat(first).startsWith("https://wa.me/94771234567?text=Hello%20Kamala%20Silva").doesNotContain("+", "#");
        long id = ((Number) JsonPath.read(answer, "$.user.id")).longValue();
        String second = JsonPath.read(postAs(admin, "/api/users/" + id + "/invite", "{\"sendBy\":\"WHATSAPP\"}")
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(), "$.whatsAppUrl");
        assertThat(mail.sent).isEmpty();

        postAs(null, "/api/auth/accept-invite", tokenJson(tokenIn(first), PASSWORD)).andExpect(status().isUnprocessableContent());
        postAs(null, "/api/auth/accept-invite", tokenJson(tokenIn(second), PASSWORD)).andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("TENANT"));
        postAs(admin, "/api/users/" + id + "/invite", "{\"sendBy\":\"WHATSAPP\"}").andExpect(status().isUnprocessableContent());
        postAs(admin, "/api/users/" + id + "/invite", "{}").andExpect(status().isBadRequest());
    }

    private static String tokenIn(String whatsAppUrl) {
        return new Email("", "", URLDecoder.decode(whatsAppUrl, StandardCharsets.UTF_8)).token();
    }

    @Test
    void oneCompanyCannotSendInvitesWithoutEnd() throws Exception {
        MockHttpSession admin = signUp("alpha");
        long id = createUser(admin, "kamala@alpha.lk", "TENANT");
        for (int i = 1; i < 30; i++) {
            postAs(admin, "/api/users/" + id + "/invite", "{\"sendBy\":\"EMAIL\"}").andExpect(status().isOk());
        }
        postAs(admin, "/api/users/" + id + "/invite", "{\"sendBy\":\"EMAIL\"}").andExpect(status().isTooManyRequests());
        createUser(signUp("beta"), "sunil@beta.lk", "WORKER");
    }

    @Test
    void aPasswordResetEndsOldSessionsAndWorksOnce() throws Exception {
        MockHttpSession old = signUp("alpha");
        postAs(null, "/api/auth/forgot-password", "{\"email\":\"admin@alpha.lk\"}").andExpect(status().isNoContent());
        String token = mail.next().token();
        // A reset link is not an invite.
        postAs(null, "/api/auth/accept-invite", tokenJson(token, "new password 1"))
                .andExpect(status().isUnprocessableContent());
        postAs(null, "/api/auth/reset-password", tokenJson(token, "new password 1")).andExpect(status().isNoContent());
        postAs(null, "/api/auth/reset-password", tokenJson(token, "new password 2"))
                .andExpect(status().isUnprocessableContent());

        getAs(old, "/api/auth/me").andExpect(status().isUnauthorized());
        login("admin@alpha.lk", "new password 1");
    }

    @Test
    void forgotPasswordDoesNotRevealWhoHasAnAccount() throws Exception {
        postAs(null, "/api/auth/forgot-password", "{\"email\":\"nobody@alpha.lk\"}").andExpect(status().isNoContent());
        assertThat(mail.sent.poll(500, TimeUnit.MILLISECONDS)).isNull();
    }

    @Test
    void aDeactivatedUserLosesAccessAtOnce() throws Exception {
        MockHttpSession admin = signUp("alpha");
        long id = createUser(admin, "sunil@alpha.lk", "WORKER");
        postAs(null, "/api/auth/accept-invite", tokenJson(mail.next().token(), PASSWORD));
        MockHttpSession worker = login("sunil@alpha.lk", PASSWORD);
        getAs(worker, "/api/auth/me").andExpect(status().isOk());

        putAs(admin, "/api/users/" + id, "{\"fullName\":\"Sunil\",\"role\":\"WORKER\",\"active\":false}")
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("INACTIVE"));
        getAs(worker, "/api/auth/me").andExpect(status().isUnauthorized());
        postAs(null, "/api/auth/login", loginJson("sunil@alpha.lk", PASSWORD)).andExpect(status().isUnauthorized());
    }

    @Test
    void anAdminCannotRemoveTheirOwnAccess() throws Exception {
        MockHttpSession admin = signUp("alpha");
        Long id = jdbc.queryForObject("select id from users", Long.class);
        putAs(admin, "/api/users/" + id, "{\"fullName\":\"N\",\"role\":\"TENANT\",\"active\":true}")
                .andExpect(status().isUnprocessableContent());
        putAs(admin, "/api/users/" + id, "{\"fullName\":\"N\",\"role\":\"COMPANY_ADMIN\",\"active\":false}")
                .andExpect(status().isUnprocessableContent());
    }

    @Test
    void unreadableAndUnknownRequestsUseTheErrorFormat() throws Exception {
        MockHttpSession admin = signUp("alpha");
        postAs(admin, "/api/users", "{bad").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("The request is not valid"));
        getAs(admin, "/api/nothing-here").andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }
}
