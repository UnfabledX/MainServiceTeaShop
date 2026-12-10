package com.leka.teashop.integration.google;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @param credentialsFile path to the service account JSON key; empty disables the integration
 * @param spreadsheetId   the product sheet, shared with the service account as editor
 * @param folderId        the Drive folder with product images, shared with the service account
 * @param rangeOfColumns  sheet range with product rows, e.g. {@code Products!A2:F}
 */
@ConfigurationProperties(prefix = "google")
public record GoogleProperties(String credentialsFile,
                               String spreadsheetId,
                               String folderId,
                               String rangeOfColumns,
                               String appName) {

    public boolean enabled() {
        return credentialsFile != null && !credentialsFile.isBlank();
    }
}
