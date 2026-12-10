package com.leka.teashop;

import org.junit.jupiter.api.Test;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The context starts, Flyway creates the schema and Hibernate validates every entity against it.
 */
class TeaShopApplicationTest extends IntegrationTest {

    @Test
    void publicPagesRender() throws Exception {
        createProduct("100.00");
        mvc.perform(get("/")).andExpect(status().isOk());
        mvc.perform(get("/showAllProductsForSale")).andExpect(status().isOk());
        mvc.perform(get("/payment-and-delivery")).andExpect(status().isOk());
        mvc.perform(get("/login")).andExpect(status().isOk());
        mvc.perform(get("/register")).andExpect(status().isOk());
        mvc.perform(get("/blog")).andExpect(status().isOk());
        mvc.perform(get("/blog/about")).andExpect(status().isOk());
        mvc.perform(get("/blog/contact")).andExpect(status().isOk());
    }
}
