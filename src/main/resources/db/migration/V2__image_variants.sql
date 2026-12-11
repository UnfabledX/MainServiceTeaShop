-- Smaller copies of stored images, made on first request (see ImageVariants).
-- data is NULL when the original is served instead: it is already small enough,
-- or its format cannot be resized (WebP, animated GIF, unreadable files).
CREATE TABLE media_image_variants
(
    image_id     bigint  NOT NULL REFERENCES media_images (id) ON DELETE CASCADE,
    width        integer NOT NULL,
    content_type text,
    data         bytea,
    PRIMARY KEY (image_id, width)
);
