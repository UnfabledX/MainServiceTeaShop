package com.leka.teashop.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;

/**
 * Model values the page layout needs on every page.
 */
@ControllerAdvice
public class LayoutModelAdvice {

    /**
     * Links that switch the language and stay on the same page, with the same filters:
     * {@code langUrls.ukr} and {@code langUrls.en}.
     */
    @ModelAttribute("langUrls")
    public Map<String, String> languageLinks(HttpServletRequest request) {
        return Map.of("ukr", withLanguage(request, "ukr"), "en", withLanguage(request, "en"));
    }

    static String withLanguage(HttpServletRequest request, String language) {
        return UriComponentsBuilder.fromPath(request.getRequestURI())
                .query(request.getQueryString())
                .replaceQueryParam("lang", language)
                .build()
                .toUriString();
    }
}
