package com.leka.teashop.media;

import com.leka.teashop.common.NotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.Collection;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class MediaService {

    private static final Set<String> ALLOWED_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif");

    private final StoredImageRepository repository;

    @Transactional
    public StoredImage store(MultipartFile file) {
        try {
            return store(file.getOriginalFilename(), file.getContentType(), file.getBytes());
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read uploaded file " + file.getOriginalFilename(), e);
        }
    }

    @Transactional
    public StoredImage store(String fileName, String contentType, byte[] data) {
        if (data == null || data.length == 0) {
            throw new IllegalArgumentException("Image " + fileName + " is empty");
        }
        String type = contentType == null ? guessContentType(fileName) : contentType.toLowerCase();
        if (!ALLOWED_TYPES.contains(type)) {
            throw new IllegalArgumentException("Unsupported image type " + type + " for " + fileName);
        }
        StoredImage image = StoredImage.builder()
                .fileName(fileName == null ? "image" : fileName)
                .contentType(type)
                .size(data.length)
                .data(data)
                .build();
        return repository.save(image);
    }

    @Transactional(readOnly = true)
    public StoredImage get(Long id) {
        StoredImage image = repository.findById(id)
                .orElseThrow(() -> new NotFoundException("Image " + id + " is not found"));
        image.getData(); // initialise the lazy column inside the transaction
        return image;
    }

    @Transactional
    public void delete(Long id) {
        repository.deleteById(id);
    }

    @Transactional
    public void deleteAll(Collection<Long> ids) {
        repository.deleteAllByIdInBatch(ids);
    }

    static String guessContentType(String fileName) {
        String name = fileName == null ? "" : fileName.toLowerCase();
        if (name.endsWith(".png")) return "image/png";
        if (name.endsWith(".webp")) return "image/webp";
        if (name.endsWith(".gif")) return "image/gif";
        return "image/jpeg";
    }
}
