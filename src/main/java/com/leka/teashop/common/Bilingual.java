package com.leka.teashop.common;

import org.springframework.context.i18n.LocaleContextHolder;

/**
 * Texts stored in both languages as "Ukrainian#&#English".
 */
public final class Bilingual {

    public static final String SEPARATOR = "#&#";

    private Bilingual() {
    }

    /** Whether the current request is in English; every other language gets Ukrainian. */
    public static boolean english() {
        return "en".equals(LocaleContextHolder.getLocale().getLanguage());
    }

    /**
     * The part for the current language: English on English pages when there is an English part,
     * the Ukrainian part otherwise. Text without the separator is returned as it is.
     */
    public static String forCurrentLanguage(String stored) {
        if (stored == null) {
            return null;
        }
        int at = stored.indexOf(SEPARATOR);
        if (at < 0) {
            return stored;
        }
        String english = stored.substring(at + SEPARATOR.length()).strip();
        return english() && !english.isEmpty() ? english : stored.substring(0, at).strip();
    }
}
