package com.rentnest.rentnest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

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
        postAs(admin, "/api/users/" + id + "/invite", null).andExpect(status().isNoContent());
        String second = mail.next().token();
        postAs(null, "/api/auth/accept-invite", tokenJson(first, PASSWORD))
                .andExpect(status().isUnprocessableContent());
        postAs(null, "/api/auth/accept-invite", tokenJson(second, PASSWORD)).andExpect(status().isOk());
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
