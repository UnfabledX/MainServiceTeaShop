package com.leka.teashop.account;

import com.leka.teashop.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;

class UserSettingsTest extends IntegrationTest {

    /**
     * Previously the address id came from a hidden form field, so a user could overwrite
     * another user's address by changing it.
     */
    @Test
    void userCannotOverwriteAnotherUsersAddress() throws Exception {
        User victim = createUser(Role.USER);
        victim.setAddressOfDelivery(AddressOfDelivery.builder()
                .country("Ukraine").city("Kyiv").operatorName("Nova Poshta").build());
        victim = userRepository.save(victim);
        Long victimAddressId = victim.getAddressOfDelivery().getId();
        User attacker = createUser(Role.USER);

        mvc.perform(post("/settings").with(user(attacker)).with(csrf())
                        .param("firstName", "Eve").param("lastName", "Attacker")
                        .param("id", victimAddressId.toString())
                        .param("country", "Nowhere").param("city", "Evil City").param("operatorName", "Evil Post"))
                .andExpect(redirectedUrl("/settings?success"));

        User victimAfter = userRepository.findById(victim.getId()).orElseThrow();
        assertThat(victimAfter.getAddressOfDelivery().getCity()).isEqualTo("Kyiv");
        User attackerAfter = userRepository.findById(attacker.getId()).orElseThrow();
        assertThat(attackerAfter.getAddressOfDelivery().getId()).isNotEqualTo(victimAddressId);
        assertThat(attackerAfter.getAddressOfDelivery().getCity()).isEqualTo("Evil City");
    }
}
