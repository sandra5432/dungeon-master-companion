package com.pardur.service;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Keeps the upload name in a private WebP RIFF chunk, independent of the editable caption. */
final class WikiImageName {
    private static final DateTimeFormatter TIME = DateTimeFormatter
            .ofPattern("yyyyMMdd-HHmmss-SSS'Z'").withZone(ZoneOffset.UTC);
    private static final Pattern NAME = Pattern.compile("[a-z0-9_]{1,100}_\\d{8}-\\d{6}-\\d{3}Z\\.webp");
    private static final int TAG = 0x4e524450; // PDRN in little endian

    private WikiImageName() {}

    static String create(String title, int id) {
        String base = WikiExportService.sanitize(title);
        if (base.isEmpty()) base = "wiki_" + id;
        return base.substring(0, Math.min(100, base.length())) + "_" + TIME.format(Instant.now()) + ".webp";
    }

    static byte[] append(byte[] webp, String name, long limit) {
        byte[] value = name.getBytes(StandardCharsets.US_ASCII);
        int size = webp.length + 8 + value.length + (value.length & 1);
        if (size > limit || (webp.length & 1) != 0 || buffer(webp).getInt(4) != webp.length - 8)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid WebP container or image too large");
        ByteBuffer result = buffer(new byte[size]);
        result.put(webp).putInt(TAG).putInt(value.length).put(value);
        result.putInt(4, size - 8);
        return result.array();
    }

    /** Treat all embedded metadata as untrusted, including on regular browser uploads. */
    static String read(byte[] data) {
        if (data.length < 20 || !WebpImages.isWebp(data)) return null;
        ByteBuffer bytes = buffer(data);
        bytes.position(12);
        while (bytes.remaining() >= 8) {
            int tag = bytes.getInt();
            int size = bytes.getInt();
            if (size < 0 || size > bytes.remaining() - (size & 1)) return null;
            if (tag == TAG && size <= 128 && bytes.remaining() == size + (size & 1)) {
                String name = new String(data, bytes.position(), size, StandardCharsets.US_ASCII);
                return NAME.matcher(name).matches() ? name : null;
            }
            bytes.position(bytes.position() + size + (size & 1));
        }
        return null;
    }

    private static ByteBuffer buffer(byte[] data) {
        return ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
    }
}
