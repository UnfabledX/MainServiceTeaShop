package com.leka.teashop.catalog;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * The admin product form. Name and description are stored as one "Ukrainian#&#English" string;
 * the form edits the two languages in separate fields. English is optional: without it the
 * English pages show the Ukrainian text.
 */
@Getter
@Setter
@NoArgsConstructor
public class ProductForm {

    static final String SEPARATOR = "#&#";

    private Long id;
    @NotBlank(message = "{notEmpty.name}")
    private String nameUA;
    private String nameEN;
    @NotBlank(message = "{notEmpty.description}")
    private String descriptionUA;
    private String descriptionEN;
    @NotNull(message = "{notNull.price}")
    @DecimalMin(value = "0.0", inclusive = false, message = "{notNegative.price}")
    @Digits(integer = 4, fraction = 2, message = "{notADigit.price}")
    private BigDecimal priceUA;
    @NotNull(message = "{notNull.price}")
    @DecimalMin(value = "0.0", inclusive = false, message = "{notNegative.price}")
    @Digits(integer = 4, fraction = 2, message = "{notADigit.price}")
    private BigDecimal priceEU;
    private ProductType type = ProductType.TEA;
    private ProductStatus status = ProductStatus.PRESENT;

    public static ProductForm of(ProductDto dto) {
        ProductForm form = new ProductForm();
        form.id = dto.getId();
        String[] name = split(dto.getName());
        form.nameUA = name[0];
        form.nameEN = name[1];
        String[] description = split(dto.getDescription());
        form.descriptionUA = description[0];
        form.descriptionEN = description[1];
        form.priceUA = dto.getPriceUA();
        form.priceEU = dto.getPriceEU();
        form.type = dto.getType() == null ? ProductType.TEA : dto.getType();
        form.status = dto.getStatus() == null ? ProductStatus.PRESENT : dto.getStatus();
        return form;
    }

    public ProductDto toDto() {
        ProductDto dto = new ProductDto();
        dto.setId(id);
        dto.setName(join(nameUA, nameEN));
        dto.setDescription(join(descriptionUA, descriptionEN));
        dto.setPriceUA(priceUA);
        dto.setPriceEU(priceEU);
        dto.setType(type);
        dto.setStatus(status == null ? ProductStatus.PRESENT : status);
        return dto;
    }

    static String join(String ukrainian, String english) {
        String ua = ukrainian == null ? "" : ukrainian.strip();
        String en = english == null ? "" : english.strip();
        return en.isEmpty() ? ua : ua + SEPARATOR + en;
    }

    static String[] split(String stored) {
        if (stored == null) {
            return new String[]{"", ""};
        }
        int at = stored.indexOf(SEPARATOR);
        return at < 0
                ? new String[]{stored.strip(), ""}
                : new String[]{stored.substring(0, at).strip(), stored.substring(at + SEPARATOR.length()).strip()};
    }
}
