package com.leka.teashop.account;

import com.leka.teashop.IntegrationTest;
import com.leka.teashop.notification.Subjects;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Duration;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PasswordResetTest extends IntegrationTest {

    /**
     * Previously the new password was applied to whatever user name the form sent, with no token check.
     */
    @Test
    void passwordCannotBeChangedWithoutValidToken() throws Exception {
        User victim = createUser(Role.ADMIN);
        String oldHash = victim.getPassword();

        mvc.perform(post("/applyNewPassword").with(csrf())
                        .param("token", "guessed")
                        .param("userName", victim.getUsername())
                        .param("password", "hacked-password")
                        .param("retypePass", "hacked-password"))
                .andExpect(redirectedUrl("/login?tokenInvalid"));

        assertThat(userRepository.findById(victim.getId()).orElseThrow().getPassword()).isEqualTo(oldHash);
    }

    @Test
    void resetLinkUsesConfiguredBaseUrlAndTokenWorksOnce() throws Exception {
        User user = createUser(Role.USER);

        mvc.perform(post("/resetPassword").with(csrf()).param("email", user.getEmail())
                        .header("Host", "evil.example"))
                .andExpect(redirectedUrl("/resetPassword?success"));

        ArgumentCaptor<MimeMessage> mail = ArgumentCaptor.forClass(MimeMessage.class);
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> verify(mailSender, atLeastOnce()).send(mail.capture()));
        String body = mail.getValue().getContent().toString();
        String token = userRepository.findById(user.getId()).orElseThrow().getPasswordResetToken();
        assertThat(body).contains("https://shop.example/confirmReset?token=" + token).doesNotContain("evil.example");

        mvc.perform(get("/confirmReset").param("token", token)).andExpect(status().isOk());
        mvc.perform(post("/applyNewPassword").with(csrf())
                        .param("token", token)
                        .param("password", "new-password")
                        .param("retypePass", "new-password"))
                .andExpect(redirectedUrl("/login?passwordChangedOk"));
        User updated = userRepository.findById(user.getId()).orElseThrow();
        assertThat(passwordEncoder.matches("new-password", updated.getPassword())).isTrue();
        assertThat(updated.getPasswordResetToken()).isNull();

        mvc.perform(post("/applyNewPassword").with(csrf())
                        .param("token", token)
                        .param("password", "other-password")
                        .param("retypePass", "other-password"))
                .andExpect(redirectedUrl("/login?tokenInvalid"));
    }

    /**
     * E-mails are sent on a background (virtual) thread after the request has ended;
     * they must still use the language the visitor was browsing in.
     */
    @Test
    void emailUsesTheVisitorsLanguage() throws Exception {
        User user = createUser(Role.USER);

        mvc.perform(post("/resetPassword").with(csrf()).param("email", user.getEmail()).param("lang", "en"))
                .andExpect(redirectedUrl("/resetPassword?success"));

        ArgumentCaptor<MimeMessage> mail = ArgumentCaptor.forClass(MimeMessage.class);
        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> verify(mailSender, atLeastOnce()).send(mail.capture()));
        assertThat(mail.getValue().getSubject()).isEqualTo(Subjects.SUBJECT_RESET_PASSWORD_EMAIL_EN);
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        User user = createUser(Role.USER);
        user.setPasswordResetToken("expired-token");
        user.setPasswordResetExpires(LocalDateTime.now().minusMinutes(1));
        userRepository.save(user);

        mvc.perform(get("/confirmReset").param("token", "expired-token"))
                .andExpect(redirectedUrl("/login?tokenInvalid"));
    }

    @Test
    void unknownEmailGetsTheSameAnswer() throws Exception {
        mvc.perform(post("/resetPassword").with(csrf()).param("email", "nobody@example.com"))
                .andExpect(redirectedUrl("/resetPassword?success"));
    }
}
