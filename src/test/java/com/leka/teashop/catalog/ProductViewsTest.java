package com.leka.teashop.catalog;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ProductViewsTest {

    @Test
    void wholeAmountsHaveNoCentsOthersHaveTwoDigits() {
        assertThat(ProductViews.hryvnia(new BigDecimal("135.00"))).isEqualTo("135 ₴");
        assertThat(ProductViews.hryvnia(new BigDecimal("400.00"))).isEqualTo("400 ₴");
        assertThat(ProductViews.euro(new BigDecimal("7.5"))).isEqualTo("€7.50");
        assertThat(ProductViews.euro(new BigDecimal("6.75"))).isEqualTo("€6.75");
        assertThat(ProductViews.euro(null)).isEqualTo("€—");
    }
}
