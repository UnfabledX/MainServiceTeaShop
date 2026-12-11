package com.leka.teashop.media;

import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

class ImageResizerTest {

    @Test
    void shrinksAJpegToTheRequestedWidthKeepingTheShape() throws IOException {
        byte[] original = jpeg(halves(1200, 800, Color.RED, Color.BLUE));

        ImageResizer.Resized resized = ImageResizer.resize(original, "image/jpeg", 480).orElseThrow();

        BufferedImage image = read(resized.data());
        assertThat(image.getWidth()).isEqualTo(480);
        assertThat(image.getHeight()).isEqualTo(320);
        assertThat(resized.contentType()).isEqualTo("image/jpeg");
        assertThat(resized.data().length).isLessThan(original.length);
    }

    @Test
    void turnsSidewaysPhonePhotosUpright() throws IOException {
        // stored 1200 × 600 (left half red, right half blue) with EXIF "turn 90° clockwise"
        byte[] original = withOrientation(jpeg(halves(1200, 600, Color.RED, Color.BLUE)), 6);
        assertThat(ImageResizer.orientation(original)).isEqualTo(6);

        BufferedImage image = read(ImageResizer.resize(original, "image/jpeg", 160).orElseThrow().data());

        assertThat(image.getWidth()).isEqualTo(160);
        assertThat(image.getHeight()).isEqualTo(320);
        // turned clockwise, the left half of the stored picture is now on top
        assertThat(isReddish(image.getRGB(80, 40))).isTrue();
        assertThat(isReddish(image.getRGB(80, 280))).isFalse();
    }

    @Test
    void servesTheOriginalWhenItCannotOrNeedNotShrink() throws IOException {
        byte[] small = jpeg(halves(300, 200, Color.RED, Color.BLUE));
        assertThat(ImageResizer.resize(small, "image/jpeg", 480)).isEmpty();
        assertThat(ImageResizer.resize(small, "image/webp", 160)).isEmpty();
        assertThat(ImageResizer.resize(small, "image/gif", 160)).isEmpty();
        assertThat(ImageResizer.resize(new byte[]{1, 2, 3}, "image/jpeg", 160)).isEmpty();
    }

    @Test
    void keepsPngTransparency() throws IOException {
        byte[] noise = noisyPng();

        ImageResizer.Resized resized = ImageResizer.resize(noise, "image/png", 160).orElseThrow();
        BufferedImage image = read(resized.data());

        assertThat(resized.contentType()).isEqualTo("image/png");
        assertThat(image.getColorModel().hasAlpha()).isTrue();
        assertThat(image.getRGB(0, 0) >>> 24).isZero();
    }

    @Test
    void readsNoOrientationFromJpegsWithoutExif() throws IOException {
        assertThat(ImageResizer.orientation(jpeg(halves(10, 10, Color.RED, Color.BLUE)))).isEqualTo(1);
        assertThat(ImageResizer.orientation(new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF})).isEqualTo(1);
    }

    private static BufferedImage halves(int width, int height, Color left, Color right) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setColor(left);
        g.fillRect(0, 0, width / 2, height);
        g.setColor(right);
        g.fillRect(width / 2, 0, width - width / 2, height);
        g.dispose();
        return image;
    }

    /** Transparent corners around a noisy middle, so the PNG is big enough to be worth shrinking. */
    private static byte[] noisyPng() throws IOException {
        BufferedImage image = new BufferedImage(800, 400, BufferedImage.TYPE_INT_ARGB);
        java.util.Random random = new java.util.Random(1);
        for (int x = 200; x < 600; x++) {
            for (int y = 100; y < 300; y++) {
                image.setRGB(x, y, 0xFF000000 | random.nextInt(0xFFFFFF));
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }

    private static byte[] jpeg(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "jpeg", out);
        return out.toByteArray();
    }

    /** Inserts an EXIF block with only the orientation tag right after the JPEG start marker. */
    private static byte[] withOrientation(byte[] jpeg, int orientation) {
        byte[] exif = {
                (byte) 0xFF, (byte) 0xE1, 0, 34,                 // APP1, length 34
                'E', 'x', 'i', 'f', 0, 0,
                'M', 'M', 0, 42, 0, 0, 0, 8,                     // big-endian TIFF, first IFD at 8
                0, 1,                                            // one entry
                0x01, 0x12, 0, 3, 0, 0, 0, 1, 0, (byte) orientation, 0, 0, // orientation, SHORT
                0, 0, 0, 0                                       // no next IFD
        };
        byte[] result = new byte[jpeg.length + exif.length];
        System.arraycopy(jpeg, 0, result, 0, 2);
        System.arraycopy(exif, 0, result, 2, exif.length);
        System.arraycopy(jpeg, 2, result, 2 + exif.length, jpeg.length - 2);
        return result;
    }

    private static BufferedImage read(byte[] data) throws IOException {
        return ImageIO.read(new ByteArrayInputStream(data));
    }

    private static boolean isReddish(int rgb) {
        int red = rgb >> 16 & 0xFF;
        int blue = rgb & 0xFF;
        return red > 150 && blue < 100;
    }
}
