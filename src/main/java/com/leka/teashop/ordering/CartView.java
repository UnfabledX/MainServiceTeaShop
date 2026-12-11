package com.leka.teashop.ordering;

import com.leka.teashop.catalog.ProductView;

import java.util.List;

/**
 * The cart as the cart page shows it.
 *
 * @param count the number of items, each product counted as many times as it is ordered
 * @param total the total in the visitor's currency
 */
public record CartView(List<Line> lines, int count, String total) {

    /**
     * One product in the cart.
     *
     * @param sum price times quantity, in the visitor's currency
     */
    public record Line(ProductView product, int quantity, String sum) {

        public boolean atMaximum() {
            return quantity >= Cart.MAX_QUANTITY;
        }
    }

    public boolean isEmpty() {
        return lines.isEmpty();
    }
}
