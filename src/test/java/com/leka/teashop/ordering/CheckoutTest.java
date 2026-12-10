package com.leka.teashop.ordering;

import com.leka.teashop.IntegrationTest;
import com.leka.teashop.account.Role;
import com.leka.teashop.account.User;
import com.leka.teashop.catalog.Product;
import com.leka.teashop.catalog.ProductStatus;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockHttpSession;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CheckoutTest extends IntegrationTest {

    @Autowired
    OrderRepository orderRepository;

    @Test
    void checkoutStoresPriceSnapshotEmptiesCartAndSendsTwoEmails() throws Exception {
        User customer = createUser(Role.USER);
        Product green = createProduct("100.00");
        Product black = createProduct("250.00");
        MockHttpSession session = new MockHttpSession();

        addToCart(session, customer, green, 2);
        addToCart(session, customer, black, 1);
        mvc.perform(get("/cart").session(session).with(user(customer))).andExpect(status().isOk());

        mvc.perform(post("/applyDeliveryOptions").session(session).with(user(customer)).with(csrf())
                        .param("firstName", "Olena").param("lastName", "Tkachenko").param("phone", "+380501234567")
                        .param("country", "Ukraine").param("city", "Lviv").param("operatorName", "Nova Poshta")
                        .param("numberOfDepartment", "12"))
                .andExpect(redirectedUrl("/?successOrderCompletion"));

        List<Order> orders = ordersOf(customer);
        assertThat(orders).hasSize(1);
        Order order = orders.get(0);
        assertThat(order.getOrderStatus()).isEqualTo(OrderStatus.IN_PROGRESS);
        assertThat(order.getItems()).extracting(OrderItem::getProductId, OrderItem::getQuantity)
                .containsExactlyInAnyOrder(
                        org.assertj.core.groups.Tuple.tuple(green.getId(), 2),
                        org.assertj.core.groups.Tuple.tuple(black.getId(), 1));

        // a later price change must not rewrite what the customer was charged
        green.setPriceUA(new BigDecimal("999.00"));
        productRepository.save(green);
        Order reloaded = orderRepository.findById(order.getId()).orElseThrow();
        assertThat(reloaded.getItems()).filteredOn(item -> item.getProductId().equals(green.getId()))
                .singleElement()
                .satisfies(item -> assertThat(item.getPriceUA()).isEqualByComparingTo("100.00"));

        // customer confirmation + admin notification, sent after commit on another thread
        await().atMost(Duration.ofSeconds(10))
                .untilAsserted(() -> verify(mailSender, times(2)).send(any(MimeMessage.class)));

        // the cart is empty: a second checkout does not create another order
        mvc.perform(post("/applyDeliveryOptions").session(session).with(user(customer)).with(csrf())
                        .param("firstName", "Olena").param("lastName", "Tkachenko")
                        .param("country", "Ukraine").param("city", "Lviv").param("operatorName", "Nova Poshta"))
                .andExpect(redirectedUrl("/cart"));
        assertThat(ordersOf(customer)).hasSize(1);
    }

    @Test
    void productDeletedWhileInCartIsDroppedAtCheckout() throws Exception {
        User customer = createUser(Role.USER);
        Product product = createProduct("80.00");
        MockHttpSession session = new MockHttpSession();
        addToCart(session, customer, product, 1);

        product.setStatus(ProductStatus.DELETED);
        productRepository.save(product);

        mvc.perform(post("/applyDeliveryOptions").session(session).with(user(customer)).with(csrf())
                        .param("firstName", "Olena").param("lastName", "Tkachenko")
                        .param("country", "Ukraine").param("city", "Lviv").param("operatorName", "Nova Poshta"))
                .andExpect(redirectedUrl("/cart"));
        assertThat(ordersOf(customer)).isEmpty();
    }

    @Test
    void deletedProductCannotBeAddedToCart() throws Exception {
        User customer = createUser(Role.USER);
        Product product = createProduct("80.00");
        product.setStatus(ProductStatus.DELETED);
        productRepository.save(product);
        MockHttpSession session = new MockHttpSession();

        addToCart(session, customer, product, 1);

        mvc.perform(post("/applyDeliveryOptions").session(session).with(user(customer)).with(csrf())
                        .param("firstName", "Olena").param("lastName", "Tkachenko")
                        .param("country", "Ukraine").param("city", "Lviv").param("operatorName", "Nova Poshta"))
                .andExpect(redirectedUrl("/cart"));
    }

    private List<Order> ordersOf(User customer) {
        return orderRepository.findByUserId(customer.getId(), Pageable.unpaged()).getContent();
    }

    private void addToCart(MockHttpSession session, User customer, Product product, int quantity) throws Exception {
        mvc.perform(post("/addToOrder").session(session).with(user(customer)).with(csrf())
                        .param("id", product.getId().toString())
                        .param("quantity", String.valueOf(quantity)))
                .andExpect(status().is3xxRedirection());
    }
}
