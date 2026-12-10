package com.leka.teashop.catalog;

import java.util.List;

/**
 * A product as the shop pages show it: name and description already in the visitor's
 * language, prices already formatted.
 *
 * @param price          the price in the visitor's currency, such as "135 ₴" or "€6.75"
 * @param otherPrice     the price in the other currency
 * @param imageIds       ids of the product photos, in order; empty when there are none
 */
public record ProductView(Long id,
                          String name,
                          String description,
                          ProductType type,
                          String price,
                          String otherPrice,
                          List<Long> imageIds,
                          boolean available) {

    public boolean hasImage() {
        return !imageIds.isEmpty();
    }

    public Long firstImageId() {
        return imageIds.isEmpty() ? null : imageIds.getFirst();
    }
}
