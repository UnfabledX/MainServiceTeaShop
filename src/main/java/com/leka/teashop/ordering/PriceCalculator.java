package com.leka.teashop.ordering;

import com.leka.teashop.catalog.ProductDto;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * Price helpers for templates ({@code @priceCalculator}). English pages show EU prices,
 * all others UA prices.
 */
@Component("priceCalculator")
public class PriceCalculator {

    public String multiply(BigDecimal price, Integer count) {
        return price.multiply(BigDecimal.valueOf(count)).toString();
    }

    /**
     * Total of the given products (whose prices may be the ones paid at checkout).
     */
    public String summarize(List<ProductDto> products, Map<Long, Integer> productIdAndCount) {
        boolean english = "en".equalsIgnoreCase(LocaleContextHolder.getLocale().getLanguage());
        BigDecimal sum = BigDecimal.ZERO;
        for (ProductDto product : products) {
            BigDecimal price = english ? product.getPriceEU() : product.getPriceUA();
            sum = sum.add(price.multiply(BigDecimal.valueOf(productIdAndCount.getOrDefault(product.getId(), 0))));
        }
        return sum.toString();
    }
}
