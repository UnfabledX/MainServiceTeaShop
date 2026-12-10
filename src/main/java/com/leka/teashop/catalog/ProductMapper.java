package com.leka.teashop.catalog;

import org.mapstruct.Builder;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;

@Mapper(componentModel = "spring", builder = @Builder(disableBuilder = true))
public interface ProductMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "status", constant = "PRESENT")
    @Mapping(target = "images", ignore = true)
    Product toEntity(ProductDto dto);

    /**
     * Copies the editable fields from the admin form; id, status and images are managed separately.
     */
    @Mapping(target = "id", ignore = true)
    @Mapping(target = "status", ignore = true)
    @Mapping(target = "images", ignore = true)
    void update(@MappingTarget Product product, ProductDto dto);

    ProductDto toDto(Product product);
}
