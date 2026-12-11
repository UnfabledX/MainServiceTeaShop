package com.leka.teashop.ordering;

import java.util.List;

/**
 * An order ready for a page: product names in the visitor's language, sums at the prices paid.
 */
public record OrderView(Long id, Long userId, String date, OrderStatus status, List<Line> lines, int count,
                        String total) {

    /** A product line; {@code name} is null when the product has since been deleted. */
    public record Line(Long productId, String name, int quantity, String sum) {
    }
}
