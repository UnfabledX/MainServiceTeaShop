package com.leka.teashop.common;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;

import static org.assertj.core.api.Assertions.assertThat;

class PagerTest {

    @Test
    void showsFirstLastAndNeighboursAndKeepsOtherParameters() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/allOrders");
        request.setQueryString("page=5&sort=createdAt&lang=en");

        Pager pager = Pager.of(5, 9, request);

        assertThat(pager.links()).extracting(Pager.Link::number).containsExactly(1, null, 4, 5, 6, null, 9);
        assertThat(pager.links().get(3).current()).isTrue();
        assertThat(pager.previousUrl()).isEqualTo("/allOrders?sort=createdAt&page=4");
        assertThat(pager.nextUrl()).isEqualTo("/allOrders?sort=createdAt&page=6");
    }

    @Test
    void hiddenForOnePageAndClampsTheCurrentPage() {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/userOrders");
        assertThat(Pager.of(1, 1, request).visible()).isFalse();
        Pager pager = Pager.of(7, 3, request);
        assertThat(pager.current()).isEqualTo(3);
        assertThat(pager.nextUrl()).isNull();
        assertThat(pager.previousUrl()).isEqualTo("/userOrders?page=2");
    }
}
