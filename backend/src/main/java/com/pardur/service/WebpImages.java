package com.pardur.service;

import net.coobird.thumbnailator.Thumbnails;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import javax.imageio.*;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.MemoryCacheImageOutputStream;
import java.awt.image.BufferedImage;
import java.io.*;
import java.util.Arrays;

/** Shared, bounded image validation and WebP conversion for all image upload paths. */
public final class WebpImages {
    private static final long MAX_PIXELS = 40_000_000L;
    private WebpImages() {}

    /** Checks the actual image bytes, keeps valid WebP and converts supported raster images. */
    public static byte[] convert(byte[] input, long maxBytes) {
        if (input == null || input.length == 0 || input.length > maxBytes)
            throw invalid("Image is empty or exceeds upload limit");
        try (ImageInputStream stream = ImageIO.createImageInputStream(new ByteArrayInputStream(input))) {
            if (stream == null) throw invalid("Unsupported image format");
            var readers = ImageIO.getImageReaders(stream);
            if (!readers.hasNext()) throw invalid("Unsupported image format");
            ImageReader reader = readers.next();
            BufferedImage image;
            String format;
            try {
                reader.setInput(stream, true, true);
                long width = reader.getWidth(0), height = reader.getHeight(0);
                if (width <= 0 || height <= 0 || width * height > MAX_PIXELS)
                    throw invalid("Image resolution is too large (max 40 megapixels)");
                format = reader.getFormatName();
                image = reader.read(0);
            } finally { reader.dispose(); }
            if (image == null) throw invalid("Unsupported image format");
            if ("webp".equalsIgnoreCase(format) && isWebp(input)) return input;
            byte[] output = write(image);
            for (double scale = 0.9; output.length > maxBytes && scale >= 0.1; scale -= 0.1) {
                output = write(Thumbnails.of(image).size(Math.max(1, (int)(image.getWidth() * scale)),
                        Math.max(1, (int)(image.getHeight() * scale))).asBufferedImage());
            }
            if (output.length > maxBytes || !isWebp(output))
                throw invalid("Image exceeds storage limit after WebP compression");
            return output;
        } catch (IOException | IllegalArgumentException e) {
            throw invalid("Invalid or unsupported image");
        }
    }

    /** Tests the WebP RIFF container signature. */
    public static boolean isWebp(byte[] bytes) {
        return bytes != null && bytes.length >= 12
                && bytes[0]=='R' && bytes[1]=='I' && bytes[2]=='F' && bytes[3]=='F'
                && bytes[8]=='W' && bytes[9]=='E' && bytes[10]=='B' && bytes[11]=='P';
    }

    private static byte[] write(BufferedImage image) throws IOException {
        var writers = ImageIO.getImageWritersByFormatName("webp");
        if (!writers.hasNext()) throw new IOException("WebP encoder unavailable");
        ImageWriter writer = writers.next();
        var buffer = new ByteArrayOutputStream();
        try (var out = new MemoryCacheImageOutputStream(buffer)) {
            writer.setOutput(out);
            ImageWriteParam param = writer.getDefaultWriteParam();
            if (param.canWriteCompressed()) {
                param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
                String[] types = param.getCompressionTypes();
                if (types != null && types.length > 0)
                    param.setCompressionType(Arrays.stream(types)
                            .filter(t -> "lossy".equalsIgnoreCase(t)).findFirst().orElse(types[0]));
                param.setCompressionQuality(0.82f);
            }
            BufferedImage normalized = new BufferedImage(image.getWidth(), image.getHeight(),
                    image.getColorModel().hasAlpha() ? BufferedImage.TYPE_4BYTE_ABGR : BufferedImage.TYPE_3BYTE_BGR);
            var graphics = normalized.createGraphics();
            try { graphics.drawImage(image, 0, 0, null); } finally { graphics.dispose(); }
            writer.write(null, new IIOImage(normalized, null, null), param);
            out.flush();
        } finally { writer.dispose(); }
        return buffer.toByteArray();
    }

    private static ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}