package com.leka.teashop.catalog;

import com.leka.teashop.IntegrationTest;
import com.leka.teashop.account.Role;
import com.leka.teashop.account.User;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProductImageTest extends IntegrationTest {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', 13, 10, 26, 10, 1, 2, 3};

    /**
     * Previously images were de-duplicated by file name, so two products uploading "1.jpg"
     * shared one row and deleting one product deleted the other's picture.
     */
    @Test
    void sameFileNameOnTwoProductsGivesTwoIndependentImages() throws Exception {
        User admin = createUser(Role.ADMIN);
        String first = "Oolong " + System.nanoTime();
        String second = "Puer " + System.nanoTime();
        addProduct(admin, first);
        addProduct(admin, second);

        Product a = productRepository.findByName(first).orElseThrow();
        Product b = productRepository.findByName(second).orElseThrow();
        Long imageA = a.getImages().get(0).getImageId();
        Long imageB = b.getImages().get(0).getImageId();
        assertThat(imageA).isNotEqualTo(imageB);

        mvc.perform(get("/image/" + imageB))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/png"))
                .andExpect(content().bytes(PNG))
                .andExpect(header().string("Cache-Control", containsString("immutable")));

        mvc.perform(multipart("/updateProduct/" + a.getId()).with(user(admin)).with(csrf())
                        .param("name", first).param("description", "d#&#d")
                        .param("priceUA", "10").param("priceEU", "1").param("type", "TEA")
                        .param("deleteImage", "on"))
                .andExpect(status().is3xxRedirection());

        mvc.perform(get("/image/" + imageA)).andExpect(status().isNotFound());
        mvc.perform(get("/image/" + imageB)).andExpect(status().isOk());
    }

    private void addProduct(User admin, String name) throws Exception {
        mvc.perform(multipart("/addProduct")
                        .file(new MockMultipartFile("files", "1.png", "image/png", PNG))
                        .with(user(admin)).with(csrf())
                        .param("name", name).param("description", "Tea#&#Tea")
                        .param("priceUA", "10").param("priceEU", "1").param("type", "TEA"))
                .andExpect(redirectedUrl("/allProducts?page=1&addSuccess"));
    }
}
