package com.leka.teashop.blog;

/**
 * A blog post in the visitor's language, ready for a page: title, subtitle and HTML content are
 * already split out of the stored "Ukrainian#&#English" strings.
 */
public record PostView(Long id, String title, String subtitle, String content, String date,
                       Long coverImageId, int readingMinutes) {

    public boolean hasCover() {
        return coverImageId != null;
    }
}
