package com.leka.teashop.common;

import org.springframework.stereotype.Component;

/**
 * Product names and descriptions in the language of the current request; templates call it
 * as {@code @productLanguageSwitcher}.
 */
@Component(value = "productLanguageSwitcher")
public class ProductLanguageSwitcher {

    public String defineLanguageOf(String description) {
        return Bilingual.forCurrentLanguage(description);
    }
}
