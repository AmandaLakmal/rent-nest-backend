package com.rentnest.rentnest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockHttpSession;

class CompanyPrivacyTests extends ApiTest {
    private static final String UPDATE =
            "{\"fullName\":\"Changed\",\"role\":\"TENANT\",\"active\":false,\"companyId\":1}";

    @Test
    void companyACannotSeeOrChangeCompanyBUsers() throws Exception {
        MockHttpSession a = signUp("alpha");
        MockHttpSession b = signUp("beta");
        long userOfB = createUser(b, "kamala@beta.lk", "TENANT");

        getAs(a, "/api/users").andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].email").value("admin@alpha.lk"));
        putAs(a, "/api/users/" + userOfB, UPDATE).andExpect(status().isNotFound());
        postAs(a, "/api/users/" + userOfB + "/invite", "{\"sendBy\":\"WHATSAPP\"}").andExpect(status().isNotFound());

        assertThat(jdbc.queryForObject("select full_name from users where id = ?", String.class, userOfB))
                .isEqualTo("Kamala Silva");
    }

    @Test
    void companyIdInTheRequestIsIgnored() throws Exception {
        MockHttpSession a = signUp("alpha");
        signUp("beta");
        Long idOfB = jdbc.queryForObject("select id from companies where subdomain = 'beta'", Long.class);
        postAs(a, "/api/users", """
                {"fullName":"X","email":"x@alpha.lk","role":"WORKER","sendBy":"EMAIL","companyId":%d,"company_id":%d}"""
                .formatted(idOfB, idOfB));
        assertThat(jdbc.queryForObject("select count(*) from users where company_id = ?", Integer.class, idOfB))
                .isEqualTo(1);
    }

    @ParameterizedTest
    @ValueSource(strings = {"TENANT", "WORKER", "LANDLORD", "PROPERTY_MANAGER"})
    void onlyAdminsManageUsers(String role) throws Exception {
        MockHttpSession admin = signUp("alpha");
        createUser(admin, "user@alpha.lk", role);
        postAs(null, "/api/auth/accept-invite", tokenJson(mail.next().token(), PASSWORD)).andExpect(status().isOk());
        MockHttpSession user = login("user@alpha.lk", PASSWORD);

        getAs(user, "/api/users").andExpect(status().isForbidden()).andExpect(jsonPath("$.status").value(403));
        postAs(user, "/api/users", "{\"fullName\":\"X\",\"email\":\"x@x.lk\",\"role\":\"COMPANY_ADMIN\",\"sendBy\":\"EMAIL\"}")
                .andExpect(status().isForbidden());
    }

    @Test
    void privateAddressesNeedALogin() throws Exception {
        getAs(null, "/api/users").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Please log in"));
        getAs(null, "/api/auth/me").andExpect(status().isUnauthorized());
    }
}
