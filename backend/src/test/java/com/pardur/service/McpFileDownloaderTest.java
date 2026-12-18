package com.pardur.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.web.server.ResponseStatusException;

import javax.net.ssl.HttpsURLConnection;
import java.io.ByteArrayInputStream;
import java.net.*;
import java.util.ArrayDeque;
import java.util.Queue;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class McpFileDownloaderTest {
    private static final String URL = "https://files.oaiusercontent.com/a?sig=private-test";
    private final Queue<HttpsURLConnection> connections = new ArrayDeque<>();
    private final McpFileDownloader downloader = new McpFileDownloader() {
        @Override InetAddress[] resolve(String host) throws UnknownHostException {
            return new InetAddress[]{InetAddress.getByName(host.startsWith("private.") ? "127.0.0.1" : "192.0.2.1")};
        }
        @Override HttpsURLConnection open(URI uri) { return connections.remove(); }
    };

    private HttpsURLConnection response(int status, String location, int bytes) throws Exception {
        var c = mock(HttpsURLConnection.class);
        when(c.getResponseCode()).thenReturn(status);
        when(c.getHeaderField("Location")).thenReturn(location);
        when(c.getContentLengthLong()).thenReturn(-1L);
        when(c.getInputStream()).thenReturn(new ByteArrayInputStream(new byte[bytes]));
        connections.add(c);
        return c;
    }

    private void rejected() {
        assertThatThrownBy(() -> downloader.download(URL, 8)).isInstanceOf(ResponseStatusException.class)
                .hasMessageNotContaining("private-test");
    }

    @Test void followsOnlyCheckedRedirectsAndAcceptsExactLimit() throws Exception {
        var first = response(302, "/next", 0);
        var last = response(200, null, 8);
        assertThat(downloader.download(URL, 8)).hasSize(8);
        verify(first).setInstanceFollowRedirects(false);
        verify(first).disconnect();
        verify(last).disconnect();
    }

    @Test void defaultTransportResolvesLocalAddressAndConstructsAnUnconnectedHttpsRequest() throws Exception {
        var transport = new McpFileDownloader();
        assertThat(transport.resolve("127.0.0.1")[0].isLoopbackAddress()).isTrue();
        var connection = transport.open(URI.create(URL));
        assertThat(connection.getURL().getProtocol()).isEqualTo("https");
        assertThat(connection.usingProxy()).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings={"https://private.oaiusercontent.com/a","https://example.org/a","http://files.oaiusercontent.com/a"})
    void checksEveryHopBeforeConnecting(String url) throws Exception {
        var first = response(307, url, 0);
        rejected();
        verify(first).disconnect();
    }

    @Test void boundedRedirects() throws Exception {
        for (int i=0;i<3;i++) response(301,"/again",0);
        rejected();
        assertThat(connections).isEmpty();
    }

    @Test void rejectsExpiredEmptyOversizedAndMissingLocation() throws Exception {
        response(403,null,1);
        response(200,null,0);
        response(200,null,9);
        response(303,null,0);
        var declared = response(200,null,1);
        when(declared.getContentLengthLong()).thenReturn(9L);
        for (int i=0;i<5;i++) rejected();
        verify(declared,never()).getInputStream();
    }

    @Test void suppressesSignedUrlOnTimeout() throws Exception {
        var c = response(200,null,8);
        when(c.getInputStream()).thenThrow(new SocketTimeoutException(URL));
        rejected();
        verify(c).disconnect();
    }
}
