package com.leka.teashop.integration.google;

import com.google.api.services.drive.model.File;
import com.leka.teashop.catalog.Product;
import com.leka.teashop.catalog.ProductImage;
import com.leka.teashop.catalog.ProductRepository;
import com.leka.teashop.catalog.ProductStatus;
import com.leka.teashop.catalog.ProductType;
import com.leka.teashop.media.MediaService;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/**
 * Imports products from the Google Sheet and their images from the Drive folder.
 * Rows are matched to existing products by name: existing products are updated, new ones created.
 * Images on Drive are named {@code <sheet id>.<n>-<file name>}. The whole import is one transaction.
 */
@Log4j2
@Service
@RequiredArgsConstructor
public class ProductImportService {

    private final GoogleService googleService;
    private final MediaService mediaService;
    private final ProductRepository productRepository;

    /** Whether the Google integration is configured, so an import can run at all. */
    public boolean isAvailable() {
        return googleService.isEnabled();
    }

    @Async
    @Transactional
    public void importFromGoogle() {
        if (!googleService.isEnabled()) {
            log.warn("Import skipped: Google integration is disabled");
            return;
        }
        List<List<Object>> rows = googleService.loadTableOfProducts();
        List<File> files = googleService.getAllImagesOfProducts();
        int imported = 0;
        for (List<Object> row : rows) {
            if (row.size() < 6 || row.get(1).toString().isBlank()) {
                log.warn("Skipping incomplete sheet row {}", row);
                continue;
            }
            Product product = productRepository.findByName(row.get(1).toString().trim())
                    .orElseGet(Product::new);
            fill(product, row);
            List<File> productFiles = filesOf(row.get(0).toString().trim(), files);
            if (!productFiles.isEmpty()) {
                replaceImages(product, productFiles);
            }
            productRepository.save(product);
            imported++;
        }
        log.info("Imported {} products from Google", imported);
    }

    private void replaceImages(Product product, List<File> files) {
        List<Long> oldImageIds = product.getImages().stream().map(ProductImage::getImageId).toList();
        if (!oldImageIds.isEmpty()) {
            product.getImages().clear();
            productRepository.saveAndFlush(product);
            mediaService.deleteAll(oldImageIds);
        }
        for (File file : files) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            googleService.downloadImageByFileId(file.getId(), bytes);
            product.addImage(mediaService.store(file.getName(), file.getMimeType(), bytes.toByteArray()).getId());
        }
    }

    private static void fill(Product product, List<Object> row) {
        product.setName(row.get(1).toString().trim());
        product.setDescription(row.get(2).toString());
        product.setPriceUA(new BigDecimal(row.get(3).toString().replace(',', '.').trim()));
        product.setPriceEU(new BigDecimal(row.get(4).toString().replace(',', '.').trim()));
        product.setType(ProductType.valueOf(row.get(5).toString().trim().toUpperCase()));
        if (product.getStatus() == null) {
            product.setStatus(ProductStatus.PRESENT);
        }
    }

    private static List<File> filesOf(String sheetId, List<File> files) {
        return files.stream()
                .filter(file -> {
                    int dot = file.getName().indexOf('.');
                    return dot > 0 && file.getName().substring(0, dot).equals(sheetId);
                })
                .sorted(Comparator.comparing(File::getName))
                .toList();
    }
}
