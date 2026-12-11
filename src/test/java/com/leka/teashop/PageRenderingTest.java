package com.leka.teashop;

import com.leka.teashop.account.Role;
import com.leka.teashop.account.User;
import com.leka.teashop.catalog.Product;
import jakarta.servlet.RequestDispatcher;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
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
                        .param("nameUA", productName).param("descriptionUA", "Чай").param("descriptionEN", "Tea")
                        .param("priceUA", "120").param("priceEU", "3").param("type", "TEA"))
                .andExpect(status().is3xxRedirection());
        Product product = productRepository.findByName(productName).orElseThrow();

        MockHttpSession session = new MockHttpSession();
        mvc.perform(post("/cart/add").session(session).with(user(customer)).with(csrf())
                .param("id", product.getId().toString()).param("quantity", "2"));
        for (String lang : new String[]{"en", "uk"}) {
            render(get("/cart").param("lang", lang).session(session).with(user(customer)));
            // the cart page again after a checkout with missing fields
            render(post("/checkout").param("lang", lang).session(session).with(user(customer)).with(csrf())
                    .param("operatorName", "Нова пошта"));
            // htmx answers
            render(post("/cart/" + product.getId() + "/increase").header("HX-Request", "true")
                    .param("lang", lang).session(session).with(user(customer)).with(csrf()));
            render(post("/cart/" + product.getId() + "/decrease").header("HX-Request", "true")
                    .param("lang", lang).session(session).with(user(customer)).with(csrf()));
        }
        mvc.perform(post("/checkout").session(session).with(user(customer)).with(csrf())
                .param("firstName", "Ivan").param("lastName", "Franko")
                .param("country", "Ukraine").param("city", "Lviv").param("operatorName", "Nova Poshta"));
        mvc.perform(post("/cart/add").session(session).with(user(customer)).with(csrf())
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

        for (String lang : new String[]{"en", "uk"}) {
            // public
            for (String page : new String[]{"/", "/catalog", "/catalog?type=TEA&sort=price-desc", "/catalog?q=Sencha",
                    "/catalog?q=nothing-like-this", "/catalog?type=nonsense", "/products/" + product.getId(),
                    "/cart", "/payment-and-delivery", "/login",
                    "/register", "/resetPassword", "/renew", "/blog", "/blog/about", "/blog/contact",
                    "/blog/post/" + postId, "/blog?page=2"}) {
                render(get(page).param("lang", lang));
            }
            render(get("/catalog").param("lang", lang).session(session).with(user(customer)));
            render(get("/catalog").param("more", "true").header("HX-Request", "true").param("lang", lang));
            render(get("/blog?more=true").header("HX-Request", "true").param("lang", lang));
            render(post("/cart/add").header("HX-Request", "true").param("id", product.getId().toString())
                    .param("lang", lang).with(csrf()));
            MvcResult notFound = mvc.perform(get("/error").param("lang", lang).accept(MediaType.TEXT_HTML)
                    .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 404)).andReturn();
            assertThat(notFound.getResolvedException()).isNull();
            assertThat(notFound.getResponse().getContentAsString()).contains("class=\"empty\"");
            // customer
            for (String page : new String[]{"/settings", "/userOrders"}) {
                render(get(page).param("lang", lang).with(user(customer)));
            }
            // admin
            for (String page : new String[]{"/adminPanel", "/allUsers", "/allOrders", "/ordersInProcess",
                    "/allProducts", "/product", "/editProduct/" + product.getId(),
                    "/editUser/" + customer.getId(), "/allProducts?q=tea&order=cheap",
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
        // a message key missing from the language files renders as ??key_uk_UA?? or ??key_en??
        assertThat(result.getResponse().getContentAsString()).as(uri).doesNotContainPattern("\\?\\?[A-Za-z][\\w.]*_(uk|en)\\w*\\?\\?");
    }
}
