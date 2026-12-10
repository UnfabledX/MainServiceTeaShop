package com.leka.teashop.blog;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class PostViewsTest {

    @Test
    void readingTimeCountsWordsOutsideTagsAndIsAtLeastOneMinute() {
        assertThat(PostViews.readingMinutes("<p>Коротко</p>")).isEqualTo(1);
        assertThat(PostViews.readingMinutes("<p>" + "word ".repeat(600) + "</p>")).isEqualTo(3);
        assertThat(PostViews.readingMinutes(null)).isEqualTo(1);
    }

    @Test
    void findsLinkedProductsOnceInOrderUpToTheLimit() {
        String html = """
                <a href="/products/5">a</a> <a href="https://notkatea.com/products/2?lang=en">b</a>
                <a href="/products/5">again</a> <a href="/catalog?type=TEA">catalog</a>
                <a href="/products/9">c</a>""";
        assertThat(PostViews.linkedProductIds(html, 4)).containsExactly(5L, 2L, 9L);
        assertThat(PostViews.linkedProductIds(html, 2)).containsExactly(5L, 2L);
        assertThat(PostViews.linkedProductIds(null, 4)).isEmpty();
    }
}
