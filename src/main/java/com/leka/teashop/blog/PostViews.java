package com.leka.teashop.blog;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
@RequiredArgsConstructor
public class PostViews {

    private static final int WORDS_PER_MINUTE = 200;
    private static final Pattern TAG = Pattern.compile("<[^>]*>");
    private static final Pattern PRODUCT_LINK = Pattern.compile("href=\"[^\"]*?/products/(\\d+)");

    private final PostLanguageSwitcher languageSwitcher;

    public PostView of(PostResponse post) {
        String content = text(post.getContent());
        return new PostView(post.getId(), text(post.getTitle()), text(post.getSubtitle()), content,
                post.getCreatedAt(), post.getBackgroundImageId(), readingMinutes(content));
    }

    /** Ids of shop products the post links to ({@code <a href="/products/12">}), in order of appearance. */
    public static Set<Long> linkedProductIds(String html, int limit) {
        Set<Long> ids = new LinkedHashSet<>();
        Matcher matcher = PRODUCT_LINK.matcher(html == null ? "" : html);
        while (matcher.find() && ids.size() < limit) {
            ids.add(Long.valueOf(matcher.group(1)));
        }
        return ids;
    }

    static int readingMinutes(String html) {
        String text = TAG.matcher(html == null ? "" : html).replaceAll(" ").strip();
        int words = text.isEmpty() ? 0 : text.split("\\s+").length;
        return Math.max(1, Math.round((float) words / WORDS_PER_MINUTE));
    }

    private String text(String stored) {
        return stored == null ? "" : languageSwitcher.defineLanguageOf(stored).strip();
    }
}
