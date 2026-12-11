package com.leka.teashop.media;

import lombok.RequiredArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

/**
 * Smaller copies of stored images for the widths pages ask for. Each copy is made on its first
 * request and kept in {@code media_image_variants}; the original is never changed. When the
 * original is served instead (see {@link ImageResizer}), that is remembered too, so it is tried once.
 */
@Log4j2
@Service
@RequiredArgsConstructor
public class ImageVariants {

    /** The widths pages ask for; any other request width is rounded up to one of these. */
    public static final List<Integer> WIDTHS = List.of(160, 480, 960, 1600);

    private final JdbcTemplate jdbc;
    private final MediaService mediaService;

    public record Served(byte[] data, String contentType) {
    }

    public static int allowedWidth(int requested) {
        return WIDTHS.stream().filter(w -> w >= requested).findFirst().orElse(WIDTHS.getLast());
    }

    public Served get(Long imageId, int requestedWidth) {
        int width = allowedWidth(requestedWidth);
        List<Optional<Served>> stored = jdbc.query(
                "select content_type, data from media_image_variants where image_id = ? and width = ?",
                (rs, i) -> {
                    byte[] data = rs.getBytes("data");
                    String type = rs.getString("content_type");
                    return data == null ? Optional.<Served>empty() : Optional.of(new Served(data, safeContentType(type)));
                },
                imageId, width);
        if (!stored.isEmpty() && stored.getFirst().isPresent()) {
            return stored.getFirst().get();
        }
        StoredImage original = mediaService.get(imageId);
        Served served = new Served(original.getData(), original.getContentType());
        if (stored.isEmpty()) {
            Optional<ImageResizer.Resized> resized =
                    ImageResizer.resize(original.getData(), original.getContentType(), width);
            jdbc.update("insert into media_image_variants (image_id, width, content_type, data) "
                        + "values (?, ?, ?, ?) on conflict do nothing",
                    imageId, width, resized.map(ImageResizer.Resized::contentType).orElse(null),
                    resized.map(ImageResizer.Resized::data).orElse(null));
            log.debug("Image {} at {} px: {}", imageId, width,
                    resized.map(r -> r.data().length + " bytes").orElse("original kept"));
            if (resized.isPresent()) {
                served = new Served(resized.get().data(), resized.get().contentType());
            }
        }
        return served;
    }

    private static String safeContentType(String type) {
        return type == null ? "image/jpeg" : type;
    }
}
