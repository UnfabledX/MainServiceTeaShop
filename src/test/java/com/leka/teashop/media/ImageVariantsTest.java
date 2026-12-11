package com.leka.teashop.media;

import com.leka.teashop.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MvcResult;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ImageVariantsTest extends IntegrationTest {

    @Autowired
    MediaService mediaService;

    @Test
    void pagesGetASmallerCopyMadeOnceAndTheOriginalStaysAsItWas() throws Exception {
        ByteArrayOutputStream jpeg = new ByteArrayOutputStream();
        BufferedImage photo = new BufferedImage(1200, 800, BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 1200; x++) {
            for (int y = 0; y < 800; y++) {
                photo.setRGB(x, y, (x * 7 + y * 13) % 0xFFFFFF);
            }
        }
        ImageIO.write(photo, "jpeg", jpeg);
        Long id = mediaService.store("photo.jpg", "image/jpeg", jpeg.toByteArray()).getId();

        MvcResult small = mvc.perform(get("/image/" + id + "?w=400"))
                .andExpect(status().isOk())
                .andExpect(header().string("ETag", "\"" + id + "-480\""))
                .andReturn();
        assertThat(ImageIO.read(new ByteArrayInputStream(small.getResponse().getContentAsByteArray())).getWidth())
                .isEqualTo(480);
        mvc.perform(get("/image/" + id + "?w=480")).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("select count(*) from media_image_variants where image_id = ?",
                Integer.class, id)).isEqualTo(1);

        // wider than the photo: the original, remembered as such
        MvcResult wide = mvc.perform(get("/image/" + id + "?w=1600")).andExpect(status().isOk()).andReturn();
        assertThat(wide.getResponse().getContentAsByteArray()).isEqualTo(jpeg.toByteArray());
        assertThat(jdbc.queryForObject("select count(*) from media_image_variants where image_id = ? and data is null",
                Integer.class, id)).isEqualTo(1);

        MvcResult original = mvc.perform(get("/image/" + id)).andExpect(status().isOk()).andReturn();
        assertThat(original.getResponse().getContentAsByteArray()).isEqualTo(jpeg.toByteArray());

        // deleting the original takes its copies along
        mediaService.delete(id);
        assertThat(jdbc.queryForObject("select count(*) from media_image_variants where image_id = ?",
                Integer.class, id)).isZero();
    }
}
