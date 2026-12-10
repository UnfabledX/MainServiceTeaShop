package com.leka.teashop.ordering;

import com.leka.teashop.IntegrationTest;
import com.leka.teashop.catalog.Product;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The cart works for visitors who have not signed in; ordering needs an account.
 */
class CartTest extends IntegrationTest {

    @Test
    void visitorAddsWithHtmxAndTheCartButtonCountsItems() throws Exception {
        Product product = createProduct("135.00");
        MockHttpSession session = new MockHttpSession();

        String added = mvc.perform(post("/cart/add").session(session).with(csrf()).header("HX-Request", "true")
                        .param("id", product.getId().toString()).param("quantity", "3"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(added).contains("id=\"cart-count\"").contains("hx-swap-oob=\"true\"").contains(">3<");

        mvc.perform(get("/cart").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("405 ₴")))
                .andExpect(content().string(containsString("/checkout")));
    }

    @Test
    void plainFormPostsRedirectToTheCart() throws Exception {
        Product product = createProduct("100.00");
        MockHttpSession session = new MockHttpSession();

        mvc.perform(post("/cart/add").session(session).with(csrf()).param("id", product.getId().toString()))
                .andExpect(redirectedUrl("/cart"));
        mvc.perform(post("/cart/" + product.getId() + "/increase").session(session).with(csrf()))
                .andExpect(redirectedUrl("/cart"));
        mvc.perform(get("/cart").session(session)).andExpect(content().string(containsString("200 ₴")));
    }

    @Test
    void removingTheLastProductReloadsThePage() throws Exception {
        Product product = createProduct("100.00");
        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/cart/add").session(session).with(csrf()).param("id", product.getId().toString()));

        mvc.perform(post("/cart/" + product.getId() + "/remove").session(session).with(csrf())
                        .header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andExpect(header().string("HX-Refresh", "true"));
    }

    @Test
    void orderingNeedsAnAccount() throws Exception {
        mvc.perform(get("/checkout")).andExpect(redirectedUrl("/login"));
        mvc.perform(post("/checkout").with(csrf())).andExpect(redirectedUrl("/login"));
    }

    @Test
    void cartChangesNeedTheCsrfToken() throws Exception {
        Product product = createProduct("100.00");
        mvc.perform(post("/cart/add").param("id", product.getId().toString())).andExpect(status().isForbidden());
    }
}
