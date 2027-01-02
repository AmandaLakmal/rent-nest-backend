package com.rentnest.rentnest;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;

/** Limits that keep the server and its costs safe from one user or one company. */
class LimitTests extends ApiTest {

    @Test
    void aCompanyCannotFillTheServerWithFiles() throws Exception {
        MockHttpSession admin = signUp("alpha");
        long unit = createUnit(admin, createProperty(admin, userId("admin@alpha.lk")), "45000", "AVAILABLE");
        upload(admin, "/api/units/" + unit + "/photos", jpeg()).andExpect(status().isCreated());
        jdbc.update("update files set size = 1024 * 1024 * 1024");
        upload(admin, "/api/units/" + unit + "/photos", jpeg()).andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.message", containsString("all of its space")));

        // Another company still has its own space.
        MockHttpSession other = signUp("beta");
        long otherUnit = createUnit(other, createProperty(other, userId("admin@beta.lk")), "45000", "AVAILABLE");
        upload(other, "/api/units/" + otherUnit + "/photos", jpeg()).andExpect(status().isCreated());
    }

    @Test
    void oneAddressCannotReceiveResetEmailsWithoutEnd() throws Exception {
        // Each call comes from another computer, so only the limit of the address counts.
        for (int i = 1; i <= 6; i++) {
            String computer = "10.9.9." + i;
            mvc.perform(post("/api/auth/forgot-password").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                    .content("{\"email\":\"someone@limited.lk\"}").with(request -> {
                        request.setRemoteAddr(computer);
                        return request;
                    })).andExpect(i <= 5 ? status().isNoContent() : status().isTooManyRequests());
        }
    }

    @Test
    void pagesCarryTheBrowserProtections() throws Exception {
        getAs(null, "/api/public/health").andExpect(status().isOk())
                .andExpect(header().string("Content-Security-Policy", containsString("default-src 'self'")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"));
    }
}
