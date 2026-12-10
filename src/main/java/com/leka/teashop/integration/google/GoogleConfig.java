package com.leka.teashop.integration.google;

import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.http.HttpRequestInitializer;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.JsonFactory;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.DriveScopes;
import com.google.api.services.sheets.v4.Sheets;
import com.google.api.services.sheets.v4.SheetsScopes;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.auth.oauth2.ServiceAccountCredentials;
import lombok.extern.log4j.Log4j2;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.GeneralSecurityException;
import java.util.List;

/**
 * Connects to Google Sheets and Drive with a service account key, so no interactive login is needed.
 * Without {@code GOOGLE_CREDENTIALS_FILE} the integration is switched off.
 */
@Log4j2
@Configuration
public class GoogleConfig {

    @Bean
    public GoogleService googleService(GoogleProperties properties) throws IOException, GeneralSecurityException {
        if (!properties.enabled()) {
            log.warn("Google integration is disabled: GOOGLE_CREDENTIALS_FILE is not set");
            return new DisabledGoogleService();
        }
        GoogleCredentials credentials;
        try (InputStream in = new FileInputStream(properties.credentialsFile())) {
            credentials = ServiceAccountCredentials.fromStream(in)
                    .createScoped(List.of(SheetsScopes.SPREADSHEETS, DriveScopes.DRIVE));
        }
        NetHttpTransport transport = GoogleNetHttpTransport.newTrustedTransport();
        JsonFactory jsonFactory = GsonFactory.getDefaultInstance();
        HttpRequestInitializer initializer = new HttpCredentialsAdapter(credentials);
        Drive drive = new Drive.Builder(transport, jsonFactory, initializer)
                .setApplicationName(properties.appName()).build();
        Sheets sheets = new Sheets.Builder(transport, jsonFactory, initializer)
                .setApplicationName(properties.appName()).build();
        log.info("Google integration enabled with service account {}",
                ((ServiceAccountCredentials) credentials).getClientEmail());
        return new GoogleServiceImpl(properties, drive, sheets);
    }
}
