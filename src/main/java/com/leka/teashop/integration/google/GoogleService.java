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

    void insertImagesOfProductIntoGoogleDrive(Product product, List<MultipartFile> files);

    void insertProductIntoGoogleSheets(Product product);

    void deleteImagesOnDriveOf(Long productId);

    String updateProductRecordInGoogleSheets(Product product);
}
