package com.leka.teashop.integration.google;

import com.google.api.client.http.ByteArrayContent;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.model.File;
import com.google.api.services.drive.model.FileList;
import com.google.api.services.sheets.v4.Sheets;
import com.google.api.services.sheets.v4.model.ValueRange;
import com.leka.teashop.catalog.Product;
import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Note on Drive: a service account has no storage of its own. Reading the shared folder works,
 * but creating or deleting files only works if the folder is on a Shared Drive (Google Workspace)
 * where the service account is a Content manager. Otherwise those calls fail and are logged.
 */
@Log4j2
@RequiredArgsConstructor
class GoogleServiceImpl implements GoogleService {

    private final GoogleProperties properties;
    private final Drive drive;
    private final Sheets sheets;

    @Override
    public boolean isEnabled() {
        return true;
    }

    @Override
    public List<List<Object>> loadTableOfProducts() {
        try {
            ValueRange response = sheets.spreadsheets().values()
                    .get(properties.spreadsheetId(), properties.rangeOfColumns())
                    .execute();
            List<List<Object>> values = response.getValues();
            log.info("Loaded {} product rows from Google Sheets", values == null ? 0 : values.size());
            return values == null ? List.of() : values;
        } catch (IOException e) {
            throw new GoogleSyncException("Cannot read the product sheet", e);
        }
    }

    @Override
    public List<File> getAllImagesOfProducts() {
        List<File> files = new ArrayList<>();
        String pageToken = null;
        try {
            do {
                FileList result = drive.files().list()
                        .setQ("'" + properties.folderId() + "' in parents and mimeType contains 'image/' and trashed = false")
                        .setSupportsAllDrives(true)
                        .setIncludeItemsFromAllDrives(true)
                        .setPageSize(100)
                        .setFields("nextPageToken, files(id, name, mimeType)")
                        .setPageToken(pageToken)
                        .execute();
                files.addAll(result.getFiles());
                pageToken = result.getNextPageToken();
            } while (pageToken != null);
        } catch (IOException e) {
            throw new GoogleSyncException("Cannot list the product image folder", e);
        }
        log.info("Found {} product images on Google Drive", files.size());
        return files;
    }

    @Override
    public void downloadImageByFileId(String fileId, OutputStream outputStream) {
        try {
            drive.files().get(fileId).setSupportsAllDrives(true).executeMediaAndDownloadTo(outputStream);
        } catch (IOException e) {
            throw new GoogleSyncException("Cannot download image " + fileId, e);
        }
    }

    /**
     * Finds the product's row by its name before the edit (then by its current name), so a rename
     * updates the same row. Photo files use the row's own number from column A; a product with no
     * row gets a new one with the next free number.
     */
    @Override
    public String syncProduct(Product product, String previousName, List<MultipartFile> newImages,
                              boolean replaceImages) {
        List<List<Object>> rows;
        try {
            rows = loadTableOfProducts();
        } catch (GoogleSyncException e) {
            log.error("Cannot read the product sheet; product {} not synced", product.getId(), e);
            return "Google Sheets read failed: " + e.getMessage();
        }
        int index = SheetRows.indexOfName(rows, previousName);
        if (index < 0) {
            index = SheetRows.indexOfName(rows, product.getName());
        }
        String key = index < 0 ? "" : SheetRows.cell(rows.get(index), 0);
        if (key.isBlank()) {
            key = SheetRows.nextKey(rows);
        }
        if (replaceImages) {
            deleteImagesWithKey(key);
        }
        uploadImages(key, newImages);
        return index < 0 ? appendRow(key, product) : updateRow(index, key, product);
    }

    private void uploadImages(String key, List<MultipartFile> files) {
        int index = 0;
        for (MultipartFile file : files) {
            String fileName = key + "." + index++ + "-" + file.getOriginalFilename();
            try {
                File metadata = new File()
                        .setName(fileName)
                        .setParents(List.of(properties.folderId()));
                File uploaded = drive.files()
                        .create(metadata, new ByteArrayContent(file.getContentType(), file.getBytes()))
                        .setSupportsAllDrives(true)
                        .setFields("id")
                        .execute();
                log.info("Uploaded {} to Google Drive as {}", fileName, uploaded.getId());
            } catch (IOException e) {
                log.error("Cannot upload {} to Google Drive (is the folder on a Shared Drive?)", fileName, e);
            }
        }
    }

    private void deleteImagesWithKey(String key) {
        try {
            for (File file : getAllImagesOfProducts()) {
                if (file.getName().startsWith(key + ".")) {
                    drive.files().delete(file.getId()).setSupportsAllDrives(true).execute();
                    log.info("Deleted {} from Google Drive", file.getName());
                }
            }
        } catch (IOException | GoogleSyncException e) {
            log.error("Cannot delete the photos of sheet row {} on Google Drive", key, e);
        }
    }

    private String appendRow(String key, Product product) {
        try {
            var result = sheets.spreadsheets().values()
                    .append(properties.spreadsheetId(), properties.rangeOfColumns(),
                            new ValueRange().setValues(List.of(row(key, product))))
                    .setValueInputOption("USER_ENTERED")
                    .setInsertDataOption("INSERT_ROWS")
                    .execute();
            return "Appended row " + key + " (" + result.getUpdates().getUpdatedCells() + " cells)";
        } catch (IOException e) {
            log.error("Cannot append product {} to Google Sheets", product.getId(), e);
            return "Google Sheets append failed: " + e.getMessage();
        }
    }

    private String updateRow(int index, String key, Product product) {
        String sheet = properties.rangeOfColumns().contains("!")
                ? properties.rangeOfColumns().substring(0, properties.rangeOfColumns().indexOf('!') + 1) : "";
        int rowNumber = firstRowOfRange() + index;
        try {
            var response = sheets.spreadsheets().values()
                    .update(properties.spreadsheetId(), sheet + "A" + rowNumber + ":F" + rowNumber,
                            new ValueRange().setValues(List.of(row(key, product))))
                    .setValueInputOption("USER_ENTERED")
                    .execute();
            return "Updated row " + key + " (" + response.getUpdatedCells() + " cells)";
        } catch (IOException e) {
            log.error("Cannot update product {} in Google Sheets", product.getId(), e);
            return "Google Sheets update failed: " + e.getMessage();
        }
    }

    /** Row number where the configured range starts, e.g. 2 for {@code Products!A2:F}. */
    private int firstRowOfRange() {
        String start = properties.rangeOfColumns().replaceAll("^.*!", "").split(":")[0];
        String digits = start.replaceAll("\\D", "");
        return digits.isEmpty() ? 1 : Integer.parseInt(digits);
    }

    private static List<Object> row(String key, Product product) {
        return List.of(key, product.getName(), product.getDescription(),
                product.getPriceUA(), product.getPriceEU(), product.getType().name());
    }
}
