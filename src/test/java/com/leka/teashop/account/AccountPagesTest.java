package com.leka.teashop.account;

import com.leka.teashop.IntegrationTest;
import com.leka.teashop.catalog.Product;
import com.leka.teashop.ordering.Order;
import com.leka.teashop.ordering.OrderItem;
import com.leka.teashop.ordering.OrderRepository;
import com.leka.teashop.ordering.OrderStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AccountPagesTest extends IntegrationTest {

    @Autowired
    OrderRepository orderRepository;

    @Test
    void loginPageExplainsWhyTheVisitorIsThere() throws Exception {
        assertThat(page(get("/login?badCredentials&lang=en")))
                .contains("Wrong login or password").contains("aria-invalid=\"true\"");
        assertThat(page(get("/login?expired&lang=en"))).contains("has expired").contains("href=\"/renew\"");
        assertThat(page(get("/login?lang=en"))).doesNotContain("class=\"alert alert");
    }

    @Test
    void signingOutLandsOnTheLoginPageWithANotice() throws Exception {
        mvc.perform(post("/logout").with(user(createUser(Role.USER))).with(csrf()))
                .andExpect(redirectedUrl("/login?logout"));
        assertThat(page(get("/login?logout&lang=en"))).contains("You have signed out");
    }

    @Test
    void registrationShowsErrorsNextToTheFields() throws Exception {
        String failed = mvc.perform(post("/register").with(csrf()).param("lang", "en")
                        .param("userName", "ab").param("email", "a@example.com")
                        .param("password", "secret-1").param("retypePass", "secret-1"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(failed).contains("aria-invalid=\"true\"").contains("field-error");

        String mismatch = mvc.perform(post("/register").with(csrf()).param("lang", "en")
                        .param("userName", "olena").param("email", "olena@example.com")
                        .param("password", "secret-1").param("retypePass", "secret-2"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(mismatch).contains("The passwords do not match");

        assertThat(page(get("/register?success&lang=en"))).contains("Almost done").doesNotContain("<form class=\"form\"");
    }

    @Test
    void settingsKeepADeliveryServiceThatIsNotInTheList() throws Exception {
        User customer = createUser(Role.USER);
        mvc.perform(post("/settings").with(user(customer)).with(csrf())
                        .param("userName", customer.getUsername()).param("email", customer.getEmail())
                        .param("firstName", "Olena").param("lastName", "Pchilka").param("phone", "+380 50 123 4567")
                        .param("country", "Україна").param("city", "Гадяч").param("operatorName", "Meest"))
                .andExpect(redirectedUrl("/settings?success"));

        assertThat(page(get("/settings?success&lang=en").with(user(customer))))
                .contains("Saved.")
                .contains("value=\"Meest\" selected=\"selected\"").doesNotContain("value=\"Нова пошта\" selected")
                .contains("Pchilka").contains("Гадяч");
    }

    @Test
    void myOrdersShowTheNewestFirstWithStatusAndPages() throws Exception {
        User customer = createUser(Role.USER);
        Product product = createProduct("135");
        IntStream.rangeClosed(1, 11).forEach(i -> {
            Order order = new Order(customer.getId(), i == 11 ? OrderStatus.FULFILLED : OrderStatus.IN_PROGRESS);
            order.addItem(new OrderItem(product.getId(), 2, new BigDecimal("135"), new BigDecimal("6.75")));
            orderRepository.save(order);
        });

        String first = page(get("/userOrders?lang=en").with(user(customer)));
        assertThat(first).contains("Sent").contains("€13.50")
                .contains("href=\"/products/" + product.getId() + "\"")
                .contains("href=\"/userOrders?page=2\"");
        assertThat(page(get("/userOrders?page=2&lang=en").with(user(customer))))
                .contains("In progress").contains("aria-current=\"page\">2<");
        assertThat(page(get("/userOrders?lang=ukr").with(user(customer)))).contains("270 ₴").contains("Надіслано");
        assertThat(page(get("/userOrders?lang=en").with(user(createUser(Role.USER)))))
                .contains("You have no orders yet");
    }

    @Test
    void adminUpdatesPaymentAndDeliveryAndVisitorsSeeTheirLanguage() throws Exception {
        User admin = createUser(Role.ADMIN);
        mvc.perform(post("/changePaymentAndDeliveryContent").with(user(admin)).with(csrf())
                        .param("contentUA", "<p>Доставка Новою поштою</p>").param("contentEU", "<p>Shipping by Nova Poshta</p>"))
                .andExpect(redirectedUrl("/payment-and-delivery?saved"));

        assertThat(page(get("/payment-and-delivery?lang=ukr"))).contains("Доставка Новою поштою")
                .doesNotContain("Shipping by").doesNotContain("changePaymentAndDeliveryContent");
        assertThat(page(get("/payment-and-delivery?lang=en"))).contains("Shipping by Nova Poshta");

        String failed = mvc.perform(post("/changePaymentAndDeliveryContent").with(user(admin)).with(csrf())
                        .param("contentUA", "").param("contentEU", "<p>x</p>").param("lang", "en"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(failed).contains("<details class=\"editor-help info-editor\" open=\"open\">")
                .contains("Shipping by Nova Poshta");
    }

    private String page(org.springframework.test.web.servlet.RequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }
}
