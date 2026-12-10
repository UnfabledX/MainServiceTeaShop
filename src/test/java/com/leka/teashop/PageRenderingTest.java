package com.leka.teashop;

import com.leka.teashop.account.Role;
import com.leka.teashop.account.User;
import com.leka.teashop.catalog.Product;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Renders every page with real data (a product with an image, an order, a cart, a blog post)
 * in both languages, so a broken Thymeleaf expression fails the build instead of a visitor's page.
 */
class PageRenderingTest extends IntegrationTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10};

    @Test
    void allPagesRender() throws Exception {
        User admin = createUser(Role.ADMIN);
        User customer = createUser(Role.USER);
        String productName = "Sencha " + System.nanoTime();
        mvc.perform(multipart("/addProduct").file(new MockMultipartFile("files", "s.png", "image/png", PNG))
                        .with(user(admin)).with(csrf())
                        .param("name", productName).param("description", "Чай#&#Tea")
                        .param("priceUA", "120").param("priceEU", "3").param("type", "TEA"))
                .andExpect(status().is3xxRedirection());
        Product product = productRepository.findByName(productName).orElseThrow();

        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/addToOrder").session(session).with(user(customer)).with(csrf())
                .param("id", product.getId().toString()).param("quantity", "2"));
        for (String lang : new String[]{"en", "ukr"}) {
            render(get("/cart").param("lang", lang).session(session).with(user(customer)));
            render(get("/deliveryOptions").param("lang", lang).session(session).with(user(customer)));
        }
        mvc.perform(post("/applyDeliveryOptions").session(session).with(user(customer)).with(csrf())
                .param("firstName", "Ivan").param("lastName", "Franko")
                .param("country", "Ukraine").param("city", "Lviv").param("operatorName", "Nova Poshta"));
        mvc.perform(post("/addToOrder").session(session).with(user(customer)).with(csrf())
                .param("id", product.getId().toString()));

        MvcResult created = mvc.perform(multipart("/blog/addPost")
                        .file(new MockMultipartFile("backgroundImage", "bg.png", "image/png", PNG))
                        .file(new MockMultipartFile("postImages", "inline.png", "image/png", PNG))
                        .with(user(admin)).with(csrf())
                        .param("titleUA", "Пост").param("titleEN", "Post")
                        .param("subtitleUA", "Під").param("subtitleEN", "Sub")
                        .param("contentUA", "<p>Текст @{inline.png}</p>").param("contentEN", "<p>Text @{inline.png}</p>"))
                .andExpect(status().is3xxRedirection()).andReturn();
        String postUrl = created.getResponse().getRedirectedUrl();
        String postId = postUrl.substring(postUrl.lastIndexOf('/') + 1);

        for (String lang : new String[]{"en", "ukr"}) {
            // public
            for (String page : new String[]{"/", "/showAllProductsForSale", "/payment-and-delivery", "/login",
                    "/register", "/resetPassword", "/renew", "/blog", "/blog/about", "/blog/contact",
                    "/blog/post/" + postId, "/blog/loadMorePosts"}) {
                render(get(page).param("lang", lang));
            }
            render(get("/showAllProductsForSale").param("lang", lang).session(session).with(user(customer)));
            // customer
            for (String page : new String[]{"/settings", "/userOrders"}) {
                render(get(page).param("lang", lang).with(user(customer)));
            }
            // admin
            for (String page : new String[]{"/adminPanel", "/allUsers", "/allOrders", "/ordersInProcess",
                    "/allProducts", "/product", "/editProduct/" + product.getId(),
                    "/editUser/" + customer.getId(), "/createAddress/" + customer.getId(),
                    "/blog/create-post", "/blog/edit-post/" + postId, "/blog/edit-about",
                    "/blog", "/blog/post/" + postId}) {
                render(get(page).param("lang", lang).with(user(admin)));
            }
        }
    }

    private void render(org.springframework.test.web.servlet.RequestBuilder request) throws Exception {
        MvcResult result = mvc.perform(request).andReturn();
        String uri = result.getRequest().getRequestURI();
        assertThat(result.getResolvedException()).as(uri).isNull();
        assertThat(result.getResponse().getStatus()).as(uri).isEqualTo(200);
    }
}
