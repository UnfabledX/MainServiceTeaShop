package com.leka.teashop.integration.google;

import com.google.api.services.drive.model.File;
import com.leka.teashop.catalog.Product;
import org.springframework.web.multipart.MultipartFile;

import java.io.OutputStream;
import java.util.List;

/**
 * Used when no service account is configured (local development, tests).
 */
class DisabledGoogleService implements GoogleService {

    @Override
    public boolean isEnabled() {
        return false;
    }

    @Override
    public List<List<Object>> loadTableOfProducts() {
        return List.of();
    }

    @Override
    public List<File> getAllImagesOfProducts() {
        return List.of();
    }

    @Override
    public void downloadImageByFileId(String fileId, OutputStream outputStream) {
    }

    @Override
    public String syncProduct(Product product, String previousName, List<MultipartFile> newImages,
                              boolean replaceImages) {
        return "Google integration is disabled";
    }
}
