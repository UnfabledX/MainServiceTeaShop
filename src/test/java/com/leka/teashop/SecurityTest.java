package com.leka.teashop;

import com.leka.teashop.account.AccountStatus;
import com.leka.teashop.account.Role;
import com.leka.teashop.account.User;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class SecurityTest extends IntegrationTest {

    /**
     * Previously "/editUser" (POST) was not on the admin list, and the form sets role and status,
     * so any logged-in user could make themselves ADMIN.
     */
    @Test
    void userCannotPromoteThemselvesToAdmin() throws Exception {
        User attacker = createUser(Role.USER);

        mvc.perform(post("/editUser/" + attacker.getId()).with(user(attacker)).with(csrf())
                        .param("userName", attacker.getUsername())
                        .param("email", attacker.getEmail())
                        .param("role", "ADMIN")
                        .param("accountStatus", "ACTIVE"))
                .andExpect(status().isForbidden());

        assertThat(userRepository.findById(attacker.getId()).orElseThrow().getRole()).isEqualTo(Role.USER);
    }

    @Test
    void fontsAreServedFromTheShopItself() throws Exception {
        mvc.perform(get("/fonts/manrope-cyrillic.woff2"))
                .andExpect(status().isOk())
                .andExpect(result -> assertThat(result.getResponse().getHeader("Cache-Control"))
                        .contains("max-age=31536000").doesNotContain("no-store"))
                .andExpect(result -> assertThat(result.getResponse().getContentType()).startsWith("font/woff2"))
                .andExpect(result -> assertThat(result.getResponse().getContentAsByteArray()).startsWith((byte) 'w', (byte) 'O', (byte) 'F', (byte) '2'));
        mvc.perform(get("/css/notka.css"))
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .containsPattern("url\\(/fonts/manrope-cyrillic-[0-9a-f]{32}\\.woff2\\)"));
        mvc.perform(get("/login"))
                .andExpect(result -> assertThat(result.getResponse().getContentAsString())
                        .doesNotContain("fonts.googleapis.com")
                        .containsPattern("/fonts/manrope-cyrillic-[0-9a-f]{32}\\.woff2")
                        .containsPattern("/css/notka-[0-9a-f]{32}\\.css"));
    }

    @Test
    void signingOutNeedsAPost() throws Exception {
        mvc.perform(get("/logout").with(user(createUser(Role.USER))))
                .andExpect(result -> assertThat(result.getResponse().getRedirectedUrl()).isNotEqualTo("/login?logout"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/addProduct", "/activate/1", "/delete/1", "/load", "/changeOrderStatus/1?status=FULFILLED",
            "/blog/editAbout", "/blog/addPost", "/blog/deletePost/1", "/changePaymentAndDeliveryContent"})
    void adminActionsAreForbiddenForUsers(String path) throws Exception {
        mvc.perform(post(path).with(user(createUser(Role.USER))).with(csrf()))
                .andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/load", "/blog/editAbout", "/addProduct"})
    void adminActionsRequireLogin(String path) throws Exception {
        mvc.perform(post(path).with(csrf()))
                .andExpect(redirectedUrl("/login"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/blog/edit-about", "/blog/create-post", "/allUsers", "/allOrders", "/allProducts"})
    void adminPagesRequireAdmin(String path) throws Exception {
        mvc.perform(get(path)).andExpect(redirectedUrl("/login"));
        mvc.perform(get(path).with(user(createUser(Role.USER)))).andExpect(status().isForbidden());
        mvc.perform(get(path).with(user(createUser(Role.ADMIN)))).andExpect(status().isOk());
    }

    @Test
    void postWithoutCsrfTokenIsRejected() throws Exception {
        mvc.perform(post("/settings").with(user(createUser(Role.USER))))
                .andExpect(status().isForbidden());
    }

    @Test
    void googleTestEndpointsAreGone() throws Exception {
        User admin = createUser(Role.ADMIN);
        mvc.perform(post("/updateSpecifiedRow").with(user(admin)).with(csrf())).andExpect(status().isNotFound());
    }

    @Test
    void bannedAndUnverifiedUsersCannotLogIn() throws Exception {
        User banned = createUser(Role.USER, AccountStatus.BANNED);
        User inactive = createUser(Role.USER, AccountStatus.INACTIVE);
        mvc.perform(post("/login").with(csrf()).param("username", banned.getUsername())
                        .param("password", "secret-password"))
                .andExpect(redirectedUrlPattern("/login?userBanned"));
        mvc.perform(post("/login").with(csrf()).param("username", inactive.getUsername())
                        .param("password", "secret-password"))
                .andExpect(redirectedUrlPattern("/login?userInactive"));
    }
}
