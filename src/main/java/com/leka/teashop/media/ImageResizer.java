package com.leka.teashop.media;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.ImageOutputStream;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.AffineTransform;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

/**
 * Makes smaller copies of JPEG and PNG images. Anything it cannot or need not shrink gives an
 * empty result, and the original is served instead: WebP and GIF (Java cannot read WebP and would
 * lose GIF animation), unreadable files (some CMYK JPEGs), images already narrow enough, and
 * copies that would come out larger than the original.
 * <p>
 * Phone photos are often stored sideways with an EXIF "orientation" tag that browsers apply. A
 * re-encoded copy has no EXIF, so the rotation is applied to the pixels here instead.
 */
final class ImageResizer {

    static final float JPEG_QUALITY = 0.82f;

    record Resized(byte[] data, String contentType) {
    }

    private ImageResizer() {
    }

    static Optional<Resized> resize(byte[] original, String contentType, int width) {
        boolean jpeg = "image/jpeg".equals(contentType);
        if (!jpeg && !"image/png".equals(contentType)) {
            return Optional.empty();
        }
        try {
            BufferedImage source = ImageIO.read(new ByteArrayInputStream(original));
            if (source == null) {
                return Optional.empty();
            }
            BufferedImage upright = jpeg ? orient(source, orientation(original)) : source;
            if (upright.getWidth() <= width) {
                return Optional.empty();
            }
            int height = Math.max(1, Math.round(upright.getHeight() * (float) width / upright.getWidth()));
            BufferedImage scaled = scale(upright, width, height,
                    jpeg ? BufferedImage.TYPE_INT_RGB : BufferedImage.TYPE_INT_ARGB);
            byte[] data = jpeg ? writeJpeg(scaled) : writePng(scaled);
            return data.length < original.length ? Optional.of(new Resized(data, contentType)) : Optional.empty();
        } catch (IOException | RuntimeException e) {
            return Optional.empty();
        }
    }

    /** Halves the image while it is more than twice too large, then scales the rest: sharp and smooth. */
    private static BufferedImage scale(BufferedImage image, int width, int height, int type) {
        BufferedImage current = image;
        int w = image.getWidth();
        int h = image.getHeight();
        do {
            w = Math.max(width, w / 2 >= width ? w / 2 : width);
            h = w == width ? height : Math.max(height, h / 2);
            BufferedImage next = new BufferedImage(w, h, type);
            Graphics2D g = next.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            if (type == BufferedImage.TYPE_INT_RGB) {
                g.setColor(java.awt.Color.WHITE);
                g.fillRect(0, 0, w, h);
            }
            g.drawImage(current, 0, 0, w, h, null);
            g.dispose();
            current = next;
        } while (w > width);
        return current;
    }

    /** Applies an EXIF orientation (1 to 8) to the pixels. */
    static BufferedImage orient(BufferedImage image, int orientation) {
        if (orientation < 2 || orientation > 8) {
            return image;
        }
        int w = image.getWidth();
        int h = image.getHeight();
        boolean turned = orientation >= 5;
        AffineTransform t = switch (orientation) {
            case 2 -> new AffineTransform(-1, 0, 0, 1, w, 0);   // mirrored
            case 3 -> new AffineTransform(-1, 0, 0, -1, w, h);  // upside down
            case 4 -> new AffineTransform(1, 0, 0, -1, 0, h);   // mirrored vertically
            case 5 -> new AffineTransform(0, 1, 1, 0, 0, 0);    // transposed
            case 6 -> new AffineTransform(0, 1, -1, 0, h, 0);   // turn 90° clockwise
            case 7 -> new AffineTransform(0, -1, -1, 0, h, w);  // transversed
            default -> new AffineTransform(0, -1, 1, 0, 0, w);  // 8: turn 90° counter-clockwise
        };
        int type = image.getColorModel().hasAlpha() ? BufferedImage.TYPE_INT_ARGB : BufferedImage.TYPE_INT_RGB;
        BufferedImage result = new BufferedImage(turned ? h : w, turned ? w : h, type);
        Graphics2D g = result.createGraphics();
        g.drawImage(image, t, null);
        g.dispose();
        return result;
    }

    /** The EXIF orientation of a JPEG: 1 (as stored) when there is none or it cannot be read. */
    static int orientation(byte[] jpeg) {
        try {
            if ((jpeg[0] & 0xFF) != 0xFF || (jpeg[1] & 0xFF) != 0xD8) {
                return 1;
            }
            int pos = 2;
            while (pos + 4 <= jpeg.length) {
                if ((jpeg[pos] & 0xFF) != 0xFF) {
                    return 1;
                }
                int marker = jpeg[pos + 1] & 0xFF;
                if (marker == 0xFF) {
                    pos++;
                    continue;
                }
                if (marker == 0xDA || marker == 0xD9) {
                    return 1; // image data starts: no metadata after this
                }
                int length = ((jpeg[pos + 2] & 0xFF) << 8) | (jpeg[pos + 3] & 0xFF);
                if (marker == 0xE1 && length > 8
                        && "Exif".equals(new String(jpeg, pos + 4, 4, StandardCharsets.ISO_8859_1))
                        && jpeg[pos + 8] == 0 && jpeg[pos + 9] == 0) {
                    return orientationInTiff(jpeg, pos + 10, pos + 2 + length);
                }
                pos += 2 + length;
            }
        } catch (RuntimeException e) {
            // a broken header: treat as not rotated
        }
        return 1;
    }

    private static int orientationInTiff(byte[] b, int start, int end) {
        boolean little = b[start] == 'I' && b[start + 1] == 'I';
        if (!little && !(b[start] == 'M' && b[start + 1] == 'M')) {
            return 1;
        }
        int ifd = start + int32(b, start + 4, little);
        int entries = int16(b, ifd, little);
        for (int i = 0; i < entries; i++) {
            int entry = ifd + 2 + i * 12;
            if (entry + 12 > end) {
                return 1;
            }
            if (int16(b, entry, little) == 0x0112) {
                int value = int16(b, entry + 8, little);
                return value >= 1 && value <= 8 ? value : 1;
            }
        }
        return 1;
    }

    private static int int16(byte[] b, int at, boolean little) {
        return little ? (b[at] & 0xFF) | (b[at + 1] & 0xFF) << 8 : (b[at] & 0xFF) << 8 | (b[at + 1] & 0xFF);
    }

    private static int int32(byte[] b, int at, boolean little) {
        return little
                ? int16(b, at, true) | int16(b, at + 2, true) << 16
                : int16(b, at, false) << 16 | int16(b, at + 2, false);
    }

    private static byte[] writeJpeg(BufferedImage image) throws IOException {
        ImageWriter writer = ImageIO.getImageWritersByFormatName("jpeg").next();
        ImageWriteParam param = writer.getDefaultWriteParam();
        param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
        param.setCompressionQuality(JPEG_QUALITY);
        param.setProgressiveMode(ImageWriteParam.MODE_DEFAULT);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ImageOutputStream stream = ImageIO.createImageOutputStream(out)) {
            writer.setOutput(stream);
            writer.write(null, new IIOImage(image, null, null), param);
        } finally {
            writer.dispose();
        }
        return out.toByteArray();
    }

    private static byte[] writePng(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
