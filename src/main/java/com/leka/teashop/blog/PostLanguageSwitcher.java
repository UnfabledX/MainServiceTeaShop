package com.leka.teashop.blog;

import com.leka.teashop.common.Bilingual;
import org.springframework.stereotype.Component;

/**
 * Post titles, subtitles and texts in the language of the current request.
 */
@Component(value = "postLanguageSwitcher")
public class PostLanguageSwitcher {

    public String defineLanguageOf(String description) {
        return Bilingual.forCurrentLanguage(description);
    }
}
