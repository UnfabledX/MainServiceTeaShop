package com.leka.teashop.catalog;

/**
 * One line of the admin product list: both names and both prices, whatever the page language.
 */
public record ProductRow(Long id, String name, String otherName, ProductType type,
                         String priceUA, String priceEU, Long imageId, boolean present) {

    static ProductRow of(ProductDto dto) {
        String[] name = ProductForm.split(dto.getName());
        Long imageId = dto.getImages() == null || dto.getImages().isEmpty()
                ? null : dto.getImages().getFirst().getImageId();
        return new ProductRow(dto.getId(), name[0], name[1], dto.getType(),
                ProductViews.hryvnia(dto.getPriceUA()), ProductViews.euro(dto.getPriceEU()),
                imageId, dto.getStatus() != ProductStatus.DELETED);
    }
}
