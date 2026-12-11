package com.leka.teashop.blog;

import com.leka.teashop.IntegrationTest;
import com.leka.teashop.account.Role;
import com.leka.teashop.account.User;
import com.leka.teashop.catalog.Product;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.Locale;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BlogTest extends IntegrationTest {

    private User admin;

    @BeforeEach
    void setUp() {
        admin = createUser(Role.ADMIN);
    }

    @Test
    void listShowsSixNewestPostsAndShowMoreAddsTheNext() throws Exception {
        IntStream.rangeClosed(1, 7).forEach(i -> createPost("Допис " + i, "Post " + i, "<p>Text</p>"));

        String firstPage = page(get("/blog?lang=en"));
        assertThat(firstPage).contains("Post 7").contains("Post 2").doesNotContain(">Post 1<")
                .contains("id=\"more\"").contains("/blog?page=2");

        String more = page(get("/blog?page=2&more=true&lang=en").header("HX-Request", "true"));
        assertThat(more).doesNotContain("<header").contains("class=\"post-card\"");

        // without JavaScript the button is a plain link to the next page
        assertThat(page(get("/blog?page=2&lang=en"))).contains("<header").contains("class=\"post-card\"");
    }

    @Test
    void blogPageLinksToAboutMeForEveryVisitor() throws Exception {
        String html = mvc.perform(get("/blog").param("lang", "uk")).andReturn().getResponse().getContentAsString();
        assertThat(html).contains("class=\"about-link\" href=\"/blog/about\">Про мене →</a>");
    }

    @Test
    void postShowsTheVisitorsLanguageDateAndLinkedProducts() throws Exception {
        Product product = createProduct("130");
        String words = IntStream.range(0, 450).mapToObj(i -> "слово").collect(Collectors.joining(" "));
        long id = createPost("Як заварювати", "How to brew",
                "<p>" + words + " <a href=\"/products/" + product.getId() + "\">чай</a></p>");

        String ukrainian = page(get("/blog/post/" + id + "?lang=uk"));
        String today = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(Locale.of("uk"))
                .format(LocalDate.now());
        assertThat(ukrainian).contains("Як заварювати").doesNotContain("How to brew")
                .contains(today)
                .contains("2 хв читання")
                .contains("Згадано в дописі").contains("href=\"/products/" + product.getId() + "\"");
        // the admin's login is not shown to visitors
        assertThat(ukrainian).doesNotContain(admin.getUsername());

        assertThat(page(get("/blog/post/" + id + "?lang=en"))).contains("How to brew").contains("Mentioned in this post");
    }

    @Test
    void postWithoutProductLinksSuggestsOtherPosts() throws Exception {
        createPost("Інший", "Another one", "<p>Text</p>");
        long id = createPost("Без товарів", "No products", "<p>Text</p>");

        assertThat(page(get("/blog/post/" + id + "?lang=en")))
                .doesNotContain("Mentioned in this post")
                .contains("More from the blog").contains("Another one");
    }

    @Test
    void editorKeepsTheFormActionWhenValidationFails() throws Exception {
        long id = createPost("Пост", "Post", "<p>Text</p>");

        String editor = page(get("/blog/edit-post/" + id + "?lang=en").with(user(admin)));
        assertThat(editor).contains("action=\"/blog/editPost/" + id + "\"").contains("Save changes");

        String failed = mvc.perform(multipart("/blog/editPost/" + id).with(user(admin)).with(csrf())
                        .param("titleUA", "").param("titleEN", "Post")
                        .param("subtitleUA", "Під").param("subtitleEN", "Sub")
                        .param("contentUA", "<p>Текст</p>").param("contentEN", "<p>Text</p>")
                        .param("lang", "en"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(failed).contains("action=\"/blog/editPost/" + id + "\"").contains("aria-invalid=\"true\"");

        assertThat(page(get("/blog/create-post?lang=en").with(user(admin))))
                .contains("action=\"/blog/addPost\"").contains("Publish");
        assertThat(page(get("/blog/edit-about?lang=en").with(user(admin))))
                .contains("action=\"/blog/editAbout\"").contains("readonly");
    }

    @Test
    void adminDeletesAPost() throws Exception {
        long id = createPost("Видалити", "Delete me", "<p>Text</p>");

        assertThat(page(get("/blog/post/" + id).with(user(admin))))
                .contains("action=\"/blog/deletePost/" + id + "\"");
        mvc.perform(post("/blog/deletePost/" + id).with(user(admin)).with(csrf()))
                .andExpect(redirectedUrl("/blog"));
        mvc.perform(get("/blog/post/" + id)).andExpect(status().isNotFound());
    }

    @Test
    void contactFormShowsErrorsNextToFields() throws Exception {
        String failed = mvc.perform(post("/blog/sendContactMessage").with(csrf())
                        .param("name", "Ivan").param("email", "not-an-email").param("message", "short")
                        .param("lang", "en"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(failed).contains("Check the highlighted fields").contains("aria-invalid=\"true\"");

        assertThat(page(get("/blog/contact?success&lang=en"))).contains("Your message has been sent");
    }

    private long createPost(String titleUA, String titleEN, String content) {
        try {
            String url = mvc.perform(multipart("/blog/addPost").with(user(admin)).with(csrf())
                            .param("titleUA", titleUA).param("titleEN", titleEN)
                            .param("subtitleUA", "Підзаголовок").param("subtitleEN", "Subtitle")
                            .param("contentUA", content).param("contentEN", content))
                    .andExpect(status().is3xxRedirection())
                    .andReturn().getResponse().getRedirectedUrl();
            return Long.parseLong(url.substring(url.lastIndexOf('/') + 1));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String page(org.springframework.test.web.servlet.RequestBuilder request) throws Exception {
        return mvc.perform(request).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    }
}
