package com.pardur.service;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import javax.net.ssl.HttpsURLConnection;
import java.io.IOException;
import java.net.URI;
import java.net.InetAddress;
import java.util.Locale;

/** Downloads only bounded ChatGPT file inputs from explicitly trusted HTTPS hosts. */
@Component
public class McpFileDownloader {
    /** Downloads a temporary file URL, with bounded redirects, timeouts and payload size. */
    public byte[] download(String url, int maxBytes) {
        try {
            URI uri = URI.create(url);
            long deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(30);
            for (int hop = 0; hop <= 2; hop++) {
                validate(uri);
                for (InetAddress address : resolve(uri.getHost())) {
                    byte[] ip = address.getAddress();
                    if (address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isSiteLocalAddress()
                            || address.isLinkLocalAddress() || address.isMulticastAddress()
                            || (ip.length == 16 && (ip[0] & 0xfe) == 0xfc)
                            || (ip.length == 4 && (ip[0] & 0xff) == 100 && (ip[1] & 0xc0) == 64))
                        throw invalid("File host is not publicly reachable");
                }
                HttpsURLConnection connection = open(uri);
                connection.setInstanceFollowRedirects(false);
                connection.setConnectTimeout(8_000);
                connection.setReadTimeout(10_000);
                connection.setRequestProperty("Accept", "image/*, application/octet-stream");
                try {
                    int status = connection.getResponseCode();
                    if (status == 301 || status == 302 || status == 303 || status == 307 || status == 308) {
                        String location = connection.getHeaderField("Location");
                        if (location == null) throw invalid("Invalid file redirect");
                        uri = uri.resolve(location);
                        continue;
                    }
                    if (status != 200) throw invalid("Image download failed or expired; attach the file again");
                    if (connection.getContentLengthLong() > maxBytes) throw invalid("Image exceeds upload limit");
                    try (var in = connection.getInputStream()) {
                        var out = new java.io.ByteArrayOutputStream();
                        byte[] chunk = new byte[8192];
                        int count;
                        while ((count = in.read(chunk)) != -1) {
                            if (System.nanoTime() > deadline || out.size() + count > maxBytes)
                                throw invalid("Image download exceeds time or size limit");
                            out.write(chunk, 0, count);
                        }
                        if (out.size() == 0) throw invalid("Empty image");
                        return out.toByteArray();
                    }
                } finally { connection.disconnect(); }
            }
            throw invalid("Too many file redirects");
        } catch (IOException | IllegalArgumentException e) {
            // Never disclose or log private signed download URLs.
            throw invalid("Image download failed or invalid file link");
        }
    }

    InetAddress[] resolve(String host) throws IOException {
        return InetAddress.getAllByName(host);
    }

    HttpsURLConnection open(URI uri) throws IOException {
        return (HttpsURLConnection) uri.toURL().openConnection(java.net.Proxy.NO_PROXY);
    }

    /** Rejects arbitrary URLs, credentials, nonstandard ports and non-OpenAI file hosts. */
    static void validate(URI uri) {
        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase(Locale.ROOT);
        boolean allowed = host.equals("oaiusercontent.com") || host.endsWith(".oaiusercontent.com")
                || ("chatgpt.com".equals(host) && uri.getPath().startsWith("/backend-api/estuary/"));
        if (!"https".equalsIgnoreCase(uri.getScheme()) || !allowed || uri.getUserInfo() != null
                || uri.getFragment() != null || (uri.getPort() != -1 && uri.getPort() != 443))
            throw invalid("Only trusted ChatGPT HTTPS file URLs are accepted");
    }

    private static ResponseStatusException invalid(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
