package com.pardur.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.pardur.security.McpTransport;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.settings.*;
import org.springframework.web.bind.annotation.*;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/** Narrow dynamic OAuth client registration for the one approved ChatGPT callback. */
@RestController
public class McpRegistrationController {
    private final RegisteredClientRepository clients;
    private final BCryptPasswordEncoder passwords;
    private final JdbcTemplate jdbc;
    private final SecureRandom random = new SecureRandom();

    public McpRegistrationController(RegisteredClientRepository clients, BCryptPasswordEncoder passwords, JdbcTemplate jdbc) {
        this.clients = clients; this.passwords = passwords; this.jdbc = jdbc;
    }

    /** Registers a new connection but grants no access to any Pardur user or data. */
    @PostMapping(value = "/oauth-register", consumes = MediaType.APPLICATION_JSON_VALUE)
    public synchronized ResponseEntity<?> register(HttpServletRequest request, @RequestBody JsonNode body) {
        McpTransport.requireHttps(request);
        JsonNode redirects = body.path("redirect_uris");
        if (!redirects.isArray() || redirects.size() != 1 || !McpTransport.REDIRECT.equals(redirects.get(0).asText()))
            return bad("invalid_redirect_uri");
        String method = body.path("token_endpoint_auth_method").asText("client_secret_basic");
        if (!List.of("none", "client_secret_basic", "client_secret_post").contains(method))
            return bad("invalid_client_metadata");

        JsonNode responseTypes = body.path("response_types");
        if (!responseTypes.isMissingNode() && (!responseTypes.isArray() || responseTypes.size() != 1
                || !"code".equals(responseTypes.get(0).asText()))) return bad("invalid_client_metadata");
        JsonNode grantTypes = body.path("grant_types");
        if (!grantTypes.isMissingNode() && (!grantTypes.isArray() || grantTypes.isEmpty()
                || java.util.stream.StreamSupport.stream(grantTypes.spliterator(), false)
                .anyMatch(n -> !List.of("authorization_code", "refresh_token").contains(n.asText()))))
            return bad("invalid_client_metadata");
        // Bounded registration storage; an anonymous registration cannot grant account access.
        Integer count = jdbc.queryForObject("SELECT COUNT(*) FROM oauth2_registered_client", Integer.class);
        if (count != null && count >= 256) return ResponseEntity.status(429).body(Map.of("error", "temporarily_unavailable"));

        boolean confidential = !"none".equals(method);
        String id = UUID.randomUUID().toString();
        var now = Instant.now();
        var builder = RegisteredClient.withId(id).clientId(id).clientIdIssuedAt(now)
                .clientName("ChatGPT - Astral Library")
                .clientAuthenticationMethod(new ClientAuthenticationMethod(method))
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri(McpTransport.REDIRECT).scope(McpTransport.SCOPE)
                .clientSettings(ClientSettings.builder().requireProofKey(true).requireAuthorizationConsent(true).build())
                .tokenSettings(TokenSettings.builder().accessTokenFormat(OAuth2TokenFormat.REFERENCE)
                        .authorizationCodeTimeToLive(Duration.ofMinutes(3)).accessTokenTimeToLive(Duration.ofHours(8))
                        .refreshTokenTimeToLive(Duration.ofDays(30)).reuseRefreshTokens(false).build());
        var result = new LinkedHashMap<String, Object>();
        result.put("client_id", id);
        result.put("client_id_issued_at", now.getEpochSecond());
        result.put("redirect_uris", List.of(McpTransport.REDIRECT));
        result.put("token_endpoint_auth_method", method);
        result.put("response_types", List.of("code"));
        result.put("scope", McpTransport.SCOPE);
        if (confidential) {
            byte[] bytes = new byte[32]; random.nextBytes(bytes);
            String secret = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            builder.clientSecret(passwords.encode(secret))
                    .authorizationGrantType(AuthorizationGrantType.REFRESH_TOKEN);
            result.put("client_secret", secret);
            result.put("client_secret_expires_at", 0);
            result.put("grant_types", List.of("authorization_code", "refresh_token"));
        } else result.put("grant_types", List.of("authorization_code"));
        clients.save(builder.build());
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(result);
    }

    private static ResponseEntity<?> bad(String error) {
        return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).body(Map.of("error", error));
    }
}