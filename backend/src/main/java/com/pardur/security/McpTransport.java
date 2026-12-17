package com.pardur.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

/** Trusts HTTPS forwarding only from the Caddy process on the same computer. */
public final class McpTransport {
    public static final String ISSUER = "https://vio-private.dyndns.org";
    public static final String RESOURCE = ISSUER + "/mcp";
    public static final String METADATA = ISSUER + "/.well-known/oauth-protected-resource/mcp";
    public static final String SCOPE = "mcp";
    public static final String REDIRECT = "https://chatgpt.com/connector_platform_oauth_redirect";

    private McpTransport() {}

    public static boolean loopback(HttpServletRequest r) {
        return List.of("127.0.0.1", "::1", "0:0:0:0:0:0:0:1").contains(r.getRemoteAddr());
    }

    /** Requires Caddy's HTTPS forwarding headers, never a direct external HTTP request. */
    public static boolean https(HttpServletRequest r) {
        return loopback(r) && "vio-private.dyndns.org".equalsIgnoreCase(r.getServerName())
                && "https".equals(r.getHeader("X-Forwarded-Proto"))
                && "vio-private.dyndns.org".equalsIgnoreCase(r.getHeader("X-Forwarded-Host"))
                && r.getHeader("X-Forwarded-For") != null
                && r.getHeader("Forwarded") == null;
    }

    public static void requireHttps(HttpServletRequest r) {
        if (!https(r)) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "HTTPS via Caddy required");
    }
}