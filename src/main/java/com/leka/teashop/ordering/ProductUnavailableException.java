package com.leka.teashop.ordering;

public class ProductUnavailableException extends RuntimeException {

    private final Long productId;

    public ProductUnavailableException(Long productId) {
        super("Product " + productId + " is not available for ordering");
        this.productId = productId;
    }

    public Long getProductId() {
        return productId;
    }
}
