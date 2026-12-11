package com.leka.teashop.config;

import com.leka.teashop.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

class LanguageTest extends IntegrationTest {

    @Test
    void ukrainianIsTheDefaultAndUsesTheIsoCode() throws Exception {
        String page = page(get("/login"), new MockHttpSession());
        assertThat(page).contains("<html lang=\"uk\"").contains("Вхід").contains("href=\"/login?lang=en\"")
                .contains("href=\"/login?lang=uk\"");
    }

    @Test
    void theLanguageStaysForTheSessionAndTheOldCodeStillWorks() throws Exception {
        MockHttpSession session = new MockHttpSession();
        assertThat(page(get("/login?lang=en"), session)).contains("<html lang=\"en\"").contains("Sign in");
        assertThat(page(get("/login"), session)).contains("Sign in");
        assertThat(page(get("/login?lang=ukr"), session)).contains("<html lang=\"uk\"").contains("Вхід");
        assertThat(page(get("/login"), session)).contains("Вхід");
    }

    private String page(org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder request,
                        MockHttpSession session) throws Exception {
        return mvc.perform(request.session(session)).andReturn().getResponse().getContentAsString();
    }
}
