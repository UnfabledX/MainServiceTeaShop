package com.leka.teashop.catalog;

import java.util.Arrays;

/**
 * Sort orders offered on the catalog page, by their value in the URL ({@code ?sort=price-asc}).
 */
public enum CatalogSort {

    /** Teas first, then jams, mushrooms, herbs and the rest; by name inside each group. */
    DEFAULT("default"),
    NAME("name"),
    PRICE_ASC("price-asc"),
    PRICE_DESC("price-desc");

    private final String param;

    CatalogSort(String param) {
        this.param = param;
    }

    public String getParam() {
        return param;
    }

    public static CatalogSort fromParam(String value) {
        return Arrays.stream(values())
                .filter(sort -> sort.param.equalsIgnoreCase(value))
                .findFirst()
                .orElse(DEFAULT);
    }
}
