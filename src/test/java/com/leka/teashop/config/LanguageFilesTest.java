package com.leka.teashop.config;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * A text missing from the Ukrainian file silently shows in English, so both files of each
 * bundle must define the same keys.
 */
class LanguageFilesTest {

    @ParameterizedTest
    @ValueSource(strings = {"ui", "messages", "blog"})
    void ukrainianAndEnglishDefineTheSameTexts(String bundle) throws IOException {
        Properties english = load("/language/" + bundle + ".properties");
        Properties ukrainian = load("/language/" + bundle + "_uk.properties");
        assertThat(ukrainian.stringPropertyNames()).as(bundle + "_uk")
                .containsExactlyInAnyOrderElementsOf(english.stringPropertyNames());
    }

    private static Properties load(String path) throws IOException {
        Properties properties = new Properties();
        try (Reader reader = new InputStreamReader(LanguageFilesTest.class.getResourceAsStream(path),
                StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        return properties;
    }
}
