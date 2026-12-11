package com.leka.teashop.catalog;

import com.leka.teashop.common.ProductLanguageSwitcher;
import lombok.RequiredArgsConstructor;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

/**
 * Turns products into {@link ProductView}s for the language of the current request.
 * English pages show euro prices first, all others hryvnia prices.
 */
@Component
@RequiredArgsConstructor
public class ProductViews {

    private final ProductLanguageSwitcher languageSwitcher;

    public ProductView of(ProductDto product) {
        boolean english = "en".equalsIgnoreCase(LocaleContextHolder.getLocale().getLanguage());
        String hryvnia = hryvnia(product.getPriceUA());
        String euro = euro(product.getPriceEU());
        List<Long> imageIds = product.getImages().stream().map(ProductImage::getImageId).toList();
        return new ProductView(
                product.getId(),
                languageSwitcher.defineLanguageOf(product.getName()).strip(),
                languageSwitcher.defineLanguageOf(product.getDescription()).strip(),
                product.getType(),
                english ? euro : hryvnia,
                english ? hryvnia : euro,
                imageIds,
                product.getStatus() == ProductStatus.PRESENT);
    }

    public List<ProductView> of(List<ProductDto> products) {
        return products.stream().map(this::of).toList();
    }

    /**
     * The amount in the visitor's currency: euro on English pages, hryvnia on all others.
     */
    public static String money(BigDecimal hryvnia, BigDecimal euro) {
        boolean english = "en".equalsIgnoreCase(LocaleContextHolder.getLocale().getLanguage());
        return english ? euro(euro) : hryvnia(hryvnia);
    }

    static String hryvnia(BigDecimal amount) {
        return plain(amount) + " ₴";
    }

    static String euro(BigDecimal amount) {
        return "€" + plain(amount);
    }

    /** 135.00 → "135", 6.5 → "6.50": whole amounts without cents, others with two digits. */
    private static String plain(BigDecimal amount) {
        if (amount == null) {
            return "—";
        }
        BigDecimal stripped = amount.stripTrailingZeros();
        return stripped.scale() <= 0
                ? stripped.toPlainString()
                : amount.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
