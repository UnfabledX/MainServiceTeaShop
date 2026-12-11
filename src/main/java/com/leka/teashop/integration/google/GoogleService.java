package com.leka.teashop.integration.google;

import com.google.api.services.drive.model.File;
import com.leka.teashop.catalog.Product;
import org.springframework.web.multipart.MultipartFile;

import java.io.OutputStream;
import java.util.List;

/**
 * Keeps the product Google Sheet and the Drive image folder in step with the shop.
 * All write operations log and swallow Google errors: the shop works without Google.
 */
public interface GoogleService {

    boolean isEnabled();

    List<List<Object>> loadTableOfProducts();

    List<File> getAllImagesOfProducts();

    void downloadImageByFileId(String fileId, OutputStream outputStream);

    /**
     * Writes an added or edited product into its sheet row, and new photos into the Drive folder.
     *
     * @param previousName  the name before the edit, to find the row after a rename; null for a new product
     * @param replaceImages whether the product's current photos on the Drive are deleted first
     * @return what happened, for the log
     */
    String syncProduct(Product product, String previousName, List<MultipartFile> newImages, boolean replaceImages);
}
