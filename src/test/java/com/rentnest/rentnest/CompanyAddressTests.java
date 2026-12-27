package com.rentnest.rentnest;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@TestPropertySource(properties = "rentnest.app-domain=rentnest.test")
class CompanyAddressTests extends ApiTest {

    @Test
    void aUserCanOnlyUseTheirOwnCompanyAddress() throws Exception {
        MockHttpSession alpha = sessionFromMainSite();

        send(meOn("alpha.rentnest.test"), alpha, null).andExpect(status().isOk());
        send(meOn("listings.rentnest.test"), alpha, null).andExpect(status().isOk());
        send(meOn("beta.rentnest.test"), alpha, null).andExpect(status().isForbidden());
        send(meOn("x.alpha.rentnest.test"), alpha, null).andExpect(status().isForbidden());
        send(meOn("alpharentnest.test"), alpha, null).andExpect(status().isForbidden());
    }

    private MockHttpSession sessionFromMainSite() throws Exception {
        return signUp("alpha");
    }

    private static MockHttpServletRequestBuilder meOn(String host) {
        return get("https://" + host + "/api/auth/me");
    }
}
