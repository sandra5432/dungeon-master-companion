package com.pardur.controller;

import com.pardur.config.McpOAuthConfig;
import com.pardur.model.User;
import com.pardur.repository.UserRepository;
import com.pardur.security.McpTransport;
import com.pardur.service.McpOAuthAuthorizations;
import com.pardur.service.UserService;
import com.pardur.dto.request.UpdateUserRequest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class McpOAuthIntegrationTest {
    @Autowired MockMvc mvc;
    @Autowired UserRepository users;
    @Autowired UserService userService;
    @Autowired BCryptPasswordEncoder passwords;
    @Autowired RegisteredClientRepository clients;
    @Autowired McpOAuthAuthorizations grants;

    private static MockHttpServletRequestBuilder proxy(MockHttpServletRequestBuilder b) {
        return b.header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-For", "192.0.2.4")
                .header("X-Forwarded-Host", "vio-private.dyndns.org")
                .with(r -> { r.setServerName("vio-private.dyndns.org"); r.setRemoteAddr("127.0.0.1"); return r; });
    }

    private User user(boolean enabled) {
        User u = new User();
        u.setUsername("oauth-" + UUID.randomUUID());
        u.setPassword(passwords.encode("test-only"));
        u.setMcpEnabled(enabled);
        return users.save(u);
    }

    @Test
    void discoveryAndProtectedTransport() throws Exception {
        mvc.perform(proxy(get("/.well-known/oauth-protected-resource/mcp")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.resource").value(McpTransport.RESOURCE));
        mvc.perform(proxy(get("/.well-known/oauth-authorization-server")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.issuer").value(McpTransport.ISSUER));
        mvc.perform(proxy(get("/mcp"))).andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", org.hamcrest.Matchers.containsString(McpTransport.METADATA)));
        mvc.perform(proxy(get("/oauth-login"))).andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("csrf")));
        mvc.perform(proxy(get("/oauth-login")).with(r -> { r.setRemoteAddr("192.0.2.9"); return r; }))
                .andExpect(status().isForbidden());
    }

    @Test
    @org.junit.jupiter.api.extension.ExtendWith(org.springframework.boot.test.system.OutputCaptureExtension.class)
    void authorizationCodeFlowWithIsolatedLoginAndPkce(org.springframework.boot.test.system.CapturedOutput output) throws Exception {
        User u = user(true);
        var registration = mvc.perform(proxy(post("/oauth-register"))
                        .contentType("application/json").content("""
                        {"redirect_uris":["https://chatgpt.com/connector_platform_oauth_redirect"],
                         "token_endpoint_auth_method":"client_secret_post",
                         "grant_types":["authorization_code","refresh_token"],"response_types":["code"]}
                        """))
                .andExpect(status().isCreated()).andReturn();
        var client = new com.fasterxml.jackson.databind.ObjectMapper().readTree(registration.getResponse().getContentAsString());
        String clientId = client.path("client_id").asText();
        String clientSecret = client.path("client_secret").asText();
        String verifier = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        String challenge = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
                java.security.MessageDigest.getInstance("SHA-256").digest(
                        verifier.getBytes(java.nio.charset.StandardCharsets.US_ASCII)));
        java.util.function.Supplier<MockHttpServletRequestBuilder> authorize = () ->
                proxy(get("/oauth2/authorize"))
                        .queryParam("response_type", "code").queryParam("client_id", clientId)
                        .queryParam("redirect_uri", McpTransport.REDIRECT).queryParam("scope", McpTransport.SCOPE)
                        .queryParam("resource", McpTransport.RESOURCE).queryParam("state", "client-state")
                        .queryParam("code_challenge", challenge).queryParam("code_challenge_method", "S256");
        var initial = mvc.perform(authorize.get()).andExpect(status().is3xxRedirection()).andReturn();
        var session = (org.springframework.mock.web.MockHttpSession) initial.getRequest().getSession(false);
        var login = mvc.perform(proxy(post("/oauth-login")).session(session)
                        .param("username", u.getUsername()).param("password", "test-only")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().is3xxRedirection()).andReturn();
        String markerHeader = login.getResponse().getHeaders("Set-Cookie").stream()
                .filter(h -> h.startsWith("PARDUR_MCP_SESSION=")).findFirst().orElseThrow();
        String marker = markerHeader.substring("PARDUR_MCP_SESSION=".length(), markerHeader.indexOf(';'));
        var cookie = new jakarta.servlet.http.Cookie("PARDUR_MCP_SESSION", marker);
        mvc.perform(get("/api/auth/status").session(session)).andExpect(status().isOk())
                .andExpect(jsonPath("$.loggedIn").value(false));
        var page = mvc.perform(authorize.get().session(session).cookie(cookie))
                .andExpect(status().isOk()).andReturn();
        String html = page.getResponse().getContentAsString();
        var statePattern = java.util.regex.Pattern.compile("name=[\"']state[\"'][^>]*value=[\"']([^\"']+)");
        var stateMatch = statePattern.matcher(html);
        org.assertj.core.api.Assertions.assertThat(stateMatch.find()).as("Consent page state").isTrue();
        String state = org.springframework.web.util.HtmlUtils.htmlUnescape(stateMatch.group(1));
        var approved = mvc.perform(proxy(post("/oauth2/authorize")).session(session).cookie(cookie)
                        .param("client_id", clientId).param("state", state)
                        .param("scope", McpTransport.SCOPE))
                .andExpect(status().is3xxRedirection()).andReturn();
        String location = approved.getResponse().getHeader("Location");
        var query = org.springframework.web.util.UriComponentsBuilder.fromUriString(location).build().getQueryParams();
        org.assertj.core.api.Assertions.assertThat(query.getFirst("iss")).isEqualTo(McpTransport.ISSUER);
        String code = query.getFirst("code");
        org.assertj.core.api.Assertions.assertThat(code).isNotBlank();
        var exchange = mvc.perform(proxy(post("/oauth2/token"))
                        .contentType("application/x-www-form-urlencoded")
                        .param("grant_type", "authorization_code").param("client_id", clientId)
                        .param("redirect_uri", McpTransport.REDIRECT).param("resource", McpTransport.RESOURCE)
                        .param("code", code).param("code_verifier", verifier).param("client_secret", clientSecret))
                .andExpect(status().isOk()).andExpect(jsonPath("$.access_token").isString()).andReturn();
        var tokens = new com.fasterxml.jackson.databind.ObjectMapper().readTree(exchange.getResponse().getContentAsString());
        String token = tokens.get("access_token").asText();
        String refresh = tokens.get("refresh_token").asText();
        var resource = mvc.perform(proxy(post("/mcp")).header("Authorization","Bearer " + token)
                .contentType("application/json").content("""
                {"jsonrpc":"2.0","id":9,"method":"resources/read","params":{"uri":"ui://pardur/wiki-image-v6.html"}}
                """)).andExpect(status().isOk()).andReturn().getResponse();
        var widgetHtml = new com.fasterxml.jackson.databind.ObjectMapper().readTree(resource.getContentAsByteArray())
                .at("/result/contents/0/text").asText();
        var key = java.util.regex.Pattern.compile("const reportKey = '([a-f0-9-]{36})'").matcher(widgetHtml);
        org.junit.jupiter.api.Assertions.assertTrue(key.find());
        var signal = " 0123456789ab init_pending 3500";
        for (String body : java.util.List.of(java.util.UUID.randomUUID() + signal, key.group(1) + signal,
                key.group(1) + " 0123456789ab capabilities 120 100011",
                key.group(1) + " 0123456789ab capabilities 130 111001",
                key.group(1) + " 0123456789ab capabilities 140 111002",
                key.group(1) + " 0123456789ab private_caption 100", key.group(1) + signal + "\nforged")) {
            mvc.perform(proxy(post("/mcp/widget-events")).contentType("text/plain;charset=UTF-8").content(body))
                    .andExpect(status().isNoContent());
        }
        var logs = output.getOut().lines().filter(line -> line.contains("MCP_IMAGE")).toList();
        org.junit.jupiter.api.Assertions.assertEquals(2, logs.stream().filter(l -> l.contains("window.openai=")).count());
        org.junit.jupiter.api.Assertions.assertTrue(logs.stream().anyMatch(l -> l.contains(
                "status=BIBLIOTHEK_FEHLT window.openai=JA selectFiles=NEIN getFileDownloadUrl=NEIN uploadFile=NEIN callTool=JA mcpBridge=JA")));
        org.junit.jupiter.api.Assertions.assertTrue(logs.stream().anyMatch(l -> l.contains("status=BIBLIOTHEK_VERFUEGBAR")));
        org.junit.jupiter.api.Assertions.assertEquals(1, logs.stream().filter(line ->
                line.contains("client=0123456789ab event=init_pending elapsedMs=3500")).count());
        org.junit.jupiter.api.Assertions.assertFalse(logs.stream().anyMatch(line ->
                line.contains(key.group(1)) || line.contains(token) || line.contains("private_caption")));
        mvc.perform(proxy(post("/mcp")).header("Authorization", "Bearer " + token)
                        .contentType("application/json").content("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}"))
                                .andExpect(status().isOk()).andExpect(jsonPath("$.result.tools.length()").value(7));
        mvc.perform(proxy(post("/oauth2/token")).contentType("application/x-www-form-urlencoded")
                .param("grant_type", "refresh_token").param("client_id", clientId)
                .param("client_secret", clientSecret).param("refresh_token", refresh)
                .param("resource", McpTransport.RESOURCE))
                .andExpect(status().isOk()).andExpect(jsonPath("$.refresh_token").isString());
        mvc.perform(proxy(post("/oauth2/token")).contentType("application/x-www-form-urlencoded")
                .param("grant_type", "refresh_token").param("client_id", clientId)
                .param("client_secret", clientSecret).param("refresh_token", refresh)
                .param("resource", McpTransport.RESOURCE))
                .andExpect(status().isBadRequest());
    }

    @Test
    void normalJsonLoginUnaffectedAndDisabledUserCannotAuthorize() throws Exception {
        User u = user(false);
        String body = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(
                java.util.Map.of("username", u.getUsername(), "password", "test-only"));
        var loggedIn = mvc.perform(post("/api/login").contentType("application/json").content(body))
                .andExpect(status().isOk()).andExpect(jsonPath("$.loggedIn").value(true)).andReturn();
        var session = (org.springframework.mock.web.MockHttpSession) loggedIn.getRequest().getSession(false);
        mvc.perform(proxy(post("/oauth-login")).session(session)
                        .param("username", u.getUsername()).param("password", "test-only")
                        .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(header().string("Location", org.hamcrest.Matchers.containsString("error")));
        mvc.perform(get("/api/auth/status").session(session))
                .andExpect(status().isOk()).andExpect(jsonPath("$.loggedIn").value(true))
                .andExpect(jsonPath("$.username").value(u.getUsername()));

        mvc.perform(proxy(post("/oauth-register")).contentType("application/json")
                        .content("{\"redirect_uris\":[\"https://other.example/callback\"]}"))
                .andExpect(status().isBadRequest());
        mvc.perform(proxy(post("/oauth-register")).contentType("application/json")
                        .content("{\"redirect_uris\":[\"https://chatgpt.com/connector_platform_oauth_redirect\"]}")
                        .with(r -> { r.setRemoteAddr("192.0.2.9"); return r; }))
                .andExpect(status().isForbidden());
    }

    @Test
    void removingGrantInvalidatesBothLookups() {
        User u = user(true);
        var client = clients.findByClientId(McpOAuthConfig.CLIENT_ID);
        var now = Instant.now();
        String token = UUID.randomUUID().toString();
        var grant = OAuth2Authorization.withRegisteredClient(client).principalName(u.getUsername())
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizedScopes(Set.of(McpTransport.SCOPE))
                .accessToken(new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, token,
                        now, now.plusSeconds(60), Set.of(McpTransport.SCOPE))).build();
        grants.save(grant);
        var stored = grants.findById(grant.getId());
        org.assertj.core.api.Assertions.assertThat(stored).isNotNull();
        grants.remove(stored);
        org.assertj.core.api.Assertions.assertThat(grants.findById(grant.getId())).isNull();
        org.assertj.core.api.Assertions.assertThat(grants.findByToken(token, null)).isNull();
    }

    @Test
    void oauthAccessIsRevokedAndNormalLoginKeepsWorking() throws Exception {
        User u = user(true);
        var client = clients.findByClientId(McpOAuthConfig.CLIENT_ID);
        String token = UUID.randomUUID().toString() + UUID.randomUUID();
        var now = Instant.now();
        grants.save(OAuth2Authorization.withRegisteredClient(client).principalName(u.getUsername())
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizedScopes(Set.of(McpTransport.SCOPE))
                .accessToken(new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, token,
                        now, now.plusSeconds(60), Set.of(McpTransport.SCOPE))).build());
        var rpc = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}";
        mvc.perform(proxy(post("/mcp")).header("Authorization", "Bearer " + token)
                .contentType("application/json").content(rpc))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.tools.length()").value(7));
        var off = new UpdateUserRequest();
        off.setMcpEnabled(false);
        userService.updateUser(u.getId(), off);
        mvc.perform(proxy(post("/mcp")).header("Authorization", "Bearer " + token)
                .contentType("application/json").content(rpc)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/auth/status").with(httpBasic(u.getUsername(), "test-only")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.loggedIn").value(true));
        off.setMcpEnabled(true);
        userService.updateUser(u.getId(), off);
        mvc.perform(proxy(post("/mcp")).header("Authorization", "Bearer " + token)
                .contentType("application/json").content(rpc)).andExpect(status().isUnauthorized());
    }

    // AL-E1-005
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings={"change","reset","delete"})
    void previousAccessAfterAccountChange(String action) throws Exception {
        User u = user(true);
        var client = clients.findByClientId(McpOAuthConfig.CLIENT_ID);
        String token = UUID.randomUUID().toString() + UUID.randomUUID();
        var now = Instant.now();
        grants.save(OAuth2Authorization.withRegisteredClient(client).principalName(u.getUsername())
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .authorizedScopes(Set.of(McpTransport.SCOPE))
                .accessToken(new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, token,
                        now, now.plusSeconds(60), Set.of(McpTransport.SCOPE))).build());
        var rpc = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}";
        mvc.perform(proxy(post("/mcp")).header("Authorization", "Bearer " + token)
                .contentType("application/json").content(rpc))
                .andExpect(status().isOk()).andExpect(jsonPath("$.result.tools.length()").value(7));

        switch (action) {
            case "change" -> userService.changePassword(u.getId(),"test-only","changed-test-only");
            case "reset" -> {
                var reset = new UpdateUserRequest();
                reset.setResetPassword(true);
                userService.updateUser(u.getId(),reset);
            }
            case "delete" -> userService.deleteUser(u.getId(),user(false).getId());
            default -> throw new AssertionError(action);
        }
        mvc.perform(proxy(post("/mcp")).header("Authorization", "Bearer " + token)
                .contentType("application/json").content(rpc)).andExpect(status().isUnauthorized());
    }
}
