package com.leka.teashop.media;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * Serves stored images. An image never changes after upload (updates create a new id),
 * so browsers and proxies may cache it for a long time.
 */
@RestController
@RequiredArgsConstructor
public class MediaController {

    private final MediaService mediaService;

    @GetMapping({"/image/{id}", "/blog/image/{id}"})
    public ResponseEntity<byte[]> getImage(@PathVariable("id") Long id) {
        StoredImage image = mediaService.get(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.getContentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .eTag("\"" + id + "\"")
                .body(image.getData());
    }
}
