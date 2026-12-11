package com.leka.teashop.catalog;

import com.leka.teashop.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class CatalogTest extends IntegrationTest {

    @Autowired
    ProductService productService;

    @Test
    void filtersByCategoryAndFindsMisspelledWords() {
        String word = uniqueWord();
        Product herb = product("Herb " + word, ProductType.HERBS, "60");
        product("Jam " + word, ProductType.JAMS, "120");

        List<Long> herbs = ids(productService.findForSale(ProductType.HERBS, word, CatalogSort.DEFAULT, 1, 50).getContent());
        assertThat(herbs).containsExactly(herb.getId());

        // one letter wrong
        String typo = word.substring(0, word.length() - 1) + "x";
        List<Long> any = ids(productService.findForSale(null, typo, CatalogSort.DEFAULT, 1, 50).getContent());
        assertThat(any).hasSize(2);
    }

    @Test
    void sortsByPrice() {
        String word = uniqueWord();
        Product cheap = product("Cheap " + word, ProductType.OTHERS, "10");
        Product dear = product("Dear " + word, ProductType.OTHERS, "900");
        Product middle = product("Middle " + word, ProductType.OTHERS, "300");

        assertThat(ids(productService.findForSale(ProductType.OTHERS, word, CatalogSort.PRICE_ASC, 1, 50).getContent()))
                .containsExactly(cheap.getId(), middle.getId(), dear.getId());
        assertThat(ids(productService.findForSale(ProductType.OTHERS, word, CatalogSort.PRICE_DESC, 1, 50).getContent()))
                .containsExactly(dear.getId(), middle.getId(), cheap.getId());
    }

    @Test
    void showMoreAnswersWithTheNextCardsOnly() throws Exception {
        String word = uniqueWord();
        IntStream.rangeClosed(1, 14).forEach(i -> product("Mushroom " + i + " " + word, ProductType.MUSHROOMS, "80"));

        String firstPage = mvc.perform(get("/catalog").param("q", word))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(firstPage).contains("id=\"more\"").contains("<header");

        String more = mvc.perform(get("/catalog").param("q", word).param("page", "2").param("more", "true")
                        .header("HX-Request", "true"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(more).doesNotContain("<header").doesNotContain("id=\"more\"").contains("class=\"product");
    }

    @Test
    void languageLinksKeepTheFilter() throws Exception {
        mvc.perform(get("/catalog?type=TEA"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("/catalog?type=TEA&amp;lang=en")));
    }

    @Test
    void eachLanguageShowsPricesInItsOwnCurrencyOnly() throws Exception {
        Product product = createProduct("140"); // €14
        String ukrainian = mvc.perform(get("/products/" + product.getId() + "?lang=uk"))
                .andReturn().getResponse().getContentAsString();
        String english = mvc.perform(get("/products/" + product.getId() + "?lang=en"))
                .andReturn().getResponse().getContentAsString();
        assertThat(ukrainian).contains("140 ₴").doesNotContain("€");
        assertThat(english).contains("€14").doesNotContain("₴");
    }

    @Test
    void unknownProductIsNotFoundAndOldLinksRedirect() throws Exception {
        mvc.perform(get("/products/987654321")).andExpect(status().isNotFound());
        mvc.perform(get("/showAllProductsForSale")).andExpect(redirectedUrl("/catalog"));
        mvc.perform(get("/search").param("search", "липа")).andExpect(redirectedUrl("/catalog?q=%D0%BB%D0%B8%D0%BF%D0%B0"));
    }

    private Product product(String name, ProductType type, String price) {
        return productRepository.save(Product.builder()
                .name(name)
                .description("Опис#&#Description")
                .priceUA(new BigDecimal(price))
                .priceEU(BigDecimal.ONE)
                .type(type)
                .build());
    }

    private static String uniqueWord() {
        return "zq" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    }

    private static List<Long> ids(List<ProductDto> products) {
        return products.stream().map(ProductDto::getId).toList();
    }
}
