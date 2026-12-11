package com.leka.teashop.media;

import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;

/**
 * Serves stored images. An image never changes after upload (updates create a new id),
 * so browsers and proxies may cache it for a long time. {@code ?w=480} asks for a smaller copy.
 */
@RestController
@RequiredArgsConstructor
public class MediaController {

    private final MediaService mediaService;
    private final ImageVariants imageVariants;

    @GetMapping({"/image/{id}", "/blog/image/{id}"})
    public ResponseEntity<byte[]> getImage(@PathVariable("id") Long id,
                                           @RequestParam(name = "w", required = false) Integer width) {
        ImageVariants.Served image;
        String tag;
        if (width == null || width <= 0) {
            StoredImage original = mediaService.get(id);
            image = new ImageVariants.Served(original.getData(), original.getContentType());
            tag = id.toString();
        } else {
            image = imageVariants.get(id, width);
            tag = id + "-" + ImageVariants.allowedWidth(width);
        }
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.contentType()))
                .cacheControl(CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable())
                .eTag("\"" + tag + "\"")
                .body(image.data());
    }
}
