package com.leka.teashop.admin;

import com.leka.teashop.IntegrationTest;
import com.leka.teashop.account.Role;
import com.leka.teashop.account.User;
import com.leka.teashop.catalog.Product;
import com.leka.teashop.catalog.ProductStatus;
import com.leka.teashop.ordering.Order;
import com.leka.teashop.ordering.OrderItem;
import com.leka.teashop.ordering.OrderRepository;
import com.leka.teashop.ordering.OrderStatus;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.RequestBuilder;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AdminPagesTest extends IntegrationTest {

    @Autowired
    OrderRepository orderRepository;

    @Test
    void productIsAddedWithBothLanguagesAndEditedInSeparateFields() throws Exception {
        User admin = createUser(Role.ADMIN);
        String name = "Чай Липовий " + System.nanoTime();

        mvc.perform(multipart("/addProduct").with(user(admin)).with(csrf())
                        .param("nameUA", name).param("nameEN", "Linden tea")
                        .param("descriptionUA", "Опис").param("descriptionEN", "Description")
                        .param("priceUA", "135").param("priceEU", "6.5").param("type", "HERBS")
                        .param("back", "/allProducts?page=2&q=tea&added"))
                .andExpect(redirectedUrl("/allProducts?page=2&q=tea&added"));

        Product saved = productRepository.findByName(name + "#&#Linden tea").orElseThrow();
        assertThat(saved.getDescription()).isEqualTo("Опис#&#Description");
        assertThat(saved.getStatus()).isEqualTo(ProductStatus.PRESENT);

        String form = page(get("/editProduct/" + saved.getId() + "?lang=en").with(user(admin)));
        assertThat(form).contains("value=\"" + name + "\"").contains("value=\"Linden tea\"")
                .contains("value=\"HERBS\" selected=\"selected\"");

        String list = page(get("/allProducts?lang=en&q=" + name.substring(4)).with(user(admin)));
        assertThat(list).contains(name).contains("Linden tea").contains("135 ₴").contains("€6.50")
                .contains("Total: 1");
    }

    @Test
    void productFormShowsErrorsNextToFields() throws Exception {
        String page = page(multipart("/addProduct").with(user(createUser(Role.ADMIN))).with(csrf())
                .param("lang", "en").param("nameUA", " ").param("descriptionUA", "d")
                .param("priceUA", "-1").param("priceEU", "1").param("type", "TEA"));
        assertThat(page).contains("Check the highlighted fields").contains("aria-invalid=\"true\"");
    }

    @Test
    void hidingAProductReturnsToTheSameListPageButNeverElsewhere() throws Exception {
        User admin = createUser(Role.ADMIN);
        Product product = createProduct("100");

        mvc.perform(post("/delete/" + product.getId()).with(user(admin)).with(csrf())
                        .param("back", "/allProducts?page=3&order=cheap"))
                .andExpect(redirectedUrl("/allProducts?page=3&order=cheap&hidden"));
        assertThat(productRepository.findById(product.getId()).orElseThrow().getStatus())
                .isEqualTo(ProductStatus.DELETED);

        mvc.perform(post("/activate/" + product.getId()).with(user(admin)).with(csrf())
                        .param("back", "https://example.com/allProducts"))
                .andExpect(redirectedUrl("/allProducts?restored"));
        mvc.perform(post("/activate/" + product.getId()).with(user(admin)).with(csrf())
                        .param("back", "//example.com/allProducts"))
                .andExpect(redirectedUrl("/allProducts?restored"));
        mvc.perform(post("/activate/" + product.getId()).with(user(admin)).with(csrf())
                        .param("back", "/login"))
                .andExpect(redirectedUrl("/allProducts?restored"));
    }

    @Test
    void customerCardSavesDetailsAndAddsAnAddressOnlyWhenFilledIn() throws Exception {
        User admin = createUser(Role.ADMIN);
        User customer = createUser(Role.USER);

        mvc.perform(post("/editUser/" + customer.getId()).with(user(admin)).with(csrf())
                        .param("userName", customer.getUsername()).param("email", customer.getEmail())
                        .param("firstName", "Olena").param("phone", "")
                        .param("role", "USER").param("accountStatus", "ACTIVE")
                        .param("country", "").param("city", "").param("operatorName", "Нова пошта"))
                .andExpect(redirectedUrl("/editUser/" + customer.getId() + "?saved"));
        User saved = userRepository.findById(customer.getId()).orElseThrow();
        assertThat(saved.getFirstName()).isEqualTo("Olena");
        assertThat(saved.getAddressOfDelivery()).isNull();

        mvc.perform(post("/editUser/" + customer.getId()).with(user(admin)).with(csrf())
                        .param("userName", customer.getUsername()).param("email", customer.getEmail())
                        .param("role", "USER").param("accountStatus", "BANNED")
                        .param("country", "Україна").param("city", "Львів")
                        .param("operatorName", "Укрпошта").param("zipCode", "79000"))
                .andExpect(redirectedUrl("/editUser/" + customer.getId() + "?saved"));
        String card = page(get("/editUser/" + customer.getId() + "?lang=en").with(user(admin)));
        assertThat(card).contains("value=\"Львів\"").contains("value=\"Укрпошта\" selected=\"selected\"")
                .contains("value=\"BANNED\" selected=\"selected\"");
    }

    @Test
    void customerCardRefusesALoginOfAnotherAccount() throws Exception {
        User admin = createUser(Role.ADMIN);
        User customer = createUser(Role.USER);
        User other = createUser(Role.USER);

        String page = page(post("/editUser/" + customer.getId()).with(user(admin)).with(csrf())
                .param("lang", "en")
                .param("userName", other.getUsername()).param("email", customer.getEmail())
                .param("role", "USER").param("accountStatus", "ACTIVE").param("operatorName", "Нова пошта"));
        assertThat(page).contains("Another account already uses this login")
                .doesNotContain("field-error\">Country");
        assertThat(userRepository.findById(customer.getId()).orElseThrow().getUsername())
                .isEqualTo(customer.getUsername());
    }

    @Test
    void adminCannotChangeTheirOwnRoleOrStatus() throws Exception {
        User admin = createUser(Role.ADMIN);

        String card = page(get("/editUser/" + admin.getId() + "?lang=en").with(user(admin)));
        assertThat(card).contains("can only be changed by another admin")
                .containsPattern("<select disabled=\"disabled\"[^>]*name=\"role\"");

        mvc.perform(post("/editUser/" + admin.getId()).with(user(admin)).with(csrf())
                        .param("userName", admin.getUsername()).param("email", admin.getEmail())
                        .param("firstName", "Lesia")
                        .param("role", "USER").param("accountStatus", "BANNED").param("operatorName", "Нова пошта"))
                .andExpect(redirectedUrl("/editUser/" + admin.getId() + "?saved"));
        User saved = userRepository.findById(admin.getId()).orElseThrow();
        assertThat(saved.getRole()).isEqualTo(Role.ADMIN);
        assertThat(saved.getAccountStatus()).isEqualTo(com.leka.teashop.account.AccountStatus.ACTIVE);
        assertThat(saved.getFirstName()).isEqualTo("Lesia");

        String other = page(get("/editUser/" + createUser(Role.ADMIN).getId() + "?lang=en").with(user(admin)));
        assertThat(other).doesNotContain("can only be changed by another admin").doesNotContain("disabled=\"disabled\"");
    }

    @Test
    void newOrdersShowTheCustomerAndAddressAndChangeStatusInPlace() throws Exception {
        User admin = createUser(Role.ADMIN);
        User customer = createUser(Role.USER);
        jdbc.update("update users set first_name = 'Olena', last_name = 'Petrenko' where id = ?", customer.getId());
        Product product = createProduct("135");
        Order order = new Order(customer.getId(), OrderStatus.IN_PROGRESS);
        order.addItem(new OrderItem(product.getId(), 2, new BigDecimal("135"), new BigDecimal("6.75")));
        order = orderRepository.save(order);
        String number = "№ " + order.getId();
        // other tests leave orders behind: make this one the oldest, first in the list of new orders
        jdbc.update("update orders set created_at = timestamp '2000-01-01 10:00' where id = ?", order.getId());

        String list = page(get("/ordersInProcess?lang=en").with(user(admin)));
        assertThat(list).contains(number).contains("Olena Petrenko").contains(customer.getEmail())
                .contains("The customer has no delivery address").contains("Mark as sent");

        mvc.perform(post("/changeOrderStatus/" + order.getId()).with(user(admin)).with(csrf())
                        .param("status", "FULFILLED").param("back", "/ordersInProcess?page=1&changed=5"))
                .andExpect(redirectedUrl("/ordersInProcess?page=1&changed=" + order.getId()));
        assertThat(orderRepository.findById(order.getId()).orElseThrow().getOrderStatus())
                .isEqualTo(OrderStatus.FULFILLED);

        // and now the newest, first in the list of all orders
        jdbc.update("update orders set created_at = now() + interval '1 day' where id = ?", order.getId());
        String all = page(get("/allOrders?lang=en&changed=" + order.getId()).with(user(admin)));
        assertThat(all).contains("Order " + number + " updated").contains("Back to in progress")
                .contains("id=\"order-" + order.getId() + "\" open");
    }

    @Test
    void adminPanelOffersTheSections() throws Exception {
        String panel = page(get("/adminPanel?lang=en").with(user(createUser(Role.ADMIN))));
        assertThat(panel).contains("href=\"/ordersInProcess\"").contains("href=\"/product\"")
                .contains("href=\"/allUsers\"").contains("not configured");
    }

    private String page(RequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }
}
