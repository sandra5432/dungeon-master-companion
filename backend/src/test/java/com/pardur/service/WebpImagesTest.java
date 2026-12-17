package com.pardur.service;

import org.junit.jupiter.api.Test;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.ByteArrayInputStream;
import javax.imageio.ImageIO;
import org.springframework.web.server.ResponseStatusException;
import static org.assertj.core.api.Assertions.*;

class WebpImagesTest {
    static byte[] example(String format) throws Exception {
        var image = new BufferedImage(64, 48, BufferedImage.TYPE_INT_RGB);
        var g = image.createGraphics();
        g.setColor(java.awt.Color.ORANGE); g.fillRect(0,0,64,48); g.dispose();
        var out = new ByteArrayOutputStream();
        assertThat(ImageIO.write(image, format, out)).isTrue();
        return out.toByteArray();
    }

    @Test void convertsNonWebpAndKeepsExistingWebp() throws Exception {
        for (String format : new String[]{"png", "jpeg", "bmp", "gif"}) {
            byte[] output = WebpImages.convert(example(format), 10_000);
            assertThat(WebpImages.isWebp(output)).isTrue();
            assertThat(ImageIO.read(new ByteArrayInputStream(output)).getWidth()).isEqualTo(64);
            assertThat(WebpImages.convert(output, 10_000)).isEqualTo(output);
        }
    }

    @Test void rejectsInvalidAndOversize() {
        assertThatThrownBy(() -> WebpImages.convert(new byte[]{1,2,3}, 10_000))
                .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> WebpImages.convert(new byte[100], 10))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test void preventsUntrustedFileUrlAccess() {
        McpFileDownloader.validate(java.net.URI.create("https://files.oaiusercontent.com/test?sig=123"));
        for (String url : new String[]{"http://files.oaiusercontent.com/test", "https://127.0.0.1/file",
                "https://files.oaiusercontent.com.evil.example/", "https://evil.example/file",
                "https://user@files.oaiusercontent.com/file", "https://files.oaiusercontent.com:8443/file"})
            assertThatThrownBy(() -> McpFileDownloader.validate(java.net.URI.create(url)))
                    .isInstanceOf(ResponseStatusException.class);
    }
}