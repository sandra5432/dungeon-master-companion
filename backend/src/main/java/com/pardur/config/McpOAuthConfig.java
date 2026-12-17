package com.pardur.config;

import com.pardur.repository.UserRepository;
import com.pardur.security.McpTransport;
import com.pardur.service.McpOAuthAuthorizations;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AuthorizationCodeRequestAuthenticationException;
import org.springframework.security.oauth2.server.authorization.authentication.OAuth2AuthorizationCodeRequestAuthenticationToken;
import org.springframework.security.oauth2.server.authorization.client.JdbcRegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClient;
import org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository;
import org.springframework.security.oauth2.server.authorization.config.annotation.web.configuration.OAuth2AuthorizationServerConfiguration;
import org.springframework.security.oauth2.server.authorization.config.annotation.web.configurers.OAuth2AuthorizationServerConfigurer;
import org.springframework.security.oauth2.server.authorization.settings.AuthorizationServerSettings;
import org.springframework.security.oauth2.server.authorization.settings.ClientSettings;
import org.springframework.security.oauth2.server.authorization.settings.OAuth2TokenFormat;
import org.springframework.security.oauth2.server.authorization.settings.TokenSettings;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.savedrequest.HttpSessionRequestCache;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.time.Duration;

/** Separate OAuth security chains; the existing website login is never used as an OAuth login. */
@Configuration
public class McpOAuthConfig {
    public static final String CLIENT_ID = "pardur-chatgpt";
    private static final String LOGIN = "/oauth-login";

    @Bean
    @org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization
    public RegisteredClientRepository mcpClients(org.springframework.jdbc.core.JdbcTemplate jdbc,
            javax.sql.DataSource dataSource,
            @org.springframework.beans.factory.annotation.Value("${spring.flyway.enabled:true}") boolean flyway) {
        if (!flyway) {
            // H2 dev profile uses Hibernate schema generation rather than Flyway.
            new org.springframework.jdbc.datasource.init.ResourceDatabasePopulator(
                    new org.springframework.core.io.ClassPathResource("db/migration/V31__mcp_oauth_storage.sql"))
                    .execute(dataSource);
        }
        var repository = new JdbcRegisteredClientRepository(jdbc);
        if (repository.findByClientId(CLIENT_ID) != null) return repository;
        var client = RegisteredClient.withId(CLIENT_ID)
                .clientId(CLIENT_ID)
                .clientName("ChatGPT – Astral Library")
                .clientAuthenticationMethod(ClientAuthenticationMethod.NONE)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri(McpTransport.REDIRECT)
                .scope(McpTransport.SCOPE)
                .clientSettings(ClientSettings.builder().requireProofKey(true)
                        .requireAuthorizationConsent(true).build())
                .tokenSettings(TokenSettings.builder().accessTokenFormat(OAuth2TokenFormat.REFERENCE)
                        .accessTokenTimeToLive(Duration.ofHours(8))
                        .authorizationCodeTimeToLive(Duration.ofMinutes(3)).build())
                .build();
        repository.save(client);
        return repository;
    }

    @Bean
    public org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationConsentService mcpConsent(
            org.springframework.jdbc.core.JdbcTemplate jdbc, RegisteredClientRepository clients) {
        return new org.springframework.security.oauth2.server.authorization.JdbcOAuth2AuthorizationConsentService(jdbc, clients);
    }

    @Bean
    public AuthorizationServerSettings mcpOAuthSettings() {
        return AuthorizationServerSettings.builder().issuer(McpTransport.ISSUER).build();
    }

    @Bean
    @Order(1)
    public SecurityFilterChain mcpAuthorizationServer(HttpSecurity http, McpOAuthAuthorizations grants, UserRepository users) throws Exception {
        OAuth2AuthorizationServerConfiguration.applyDefaultSecurity(http);
        http.getConfigurer(OAuth2AuthorizationServerConfigurer.class)
                .authorizationService(grants)
                .authorizationServerMetadataEndpoint(metadata -> metadata.authorizationServerMetadataCustomizer(
                        claims -> claims.claim("authorization_response_iss_parameter_supported", true)
                                .claim("token_endpoint_auth_methods_supported", java.util.List.of("none", "client_secret_basic", "client_secret_post"))
                                .claim("registration_endpoint", McpTransport.ISSUER + "/oauth-register")
                                .claim("scopes_supported", java.util.List.of(McpTransport.SCOPE))))
                .authorizationEndpoint(endpoint -> endpoint
                        .authorizationResponseHandler((request, response, authentication) -> {
                            var code = (OAuth2AuthorizationCodeRequestAuthenticationToken) authentication;
                            if (!McpTransport.REDIRECT.equals(code.getRedirectUri())) {
                                response.sendError(400); return;
                            }
                            var target = UriComponentsBuilder.fromUriString(McpTransport.REDIRECT)
                                    .queryParam("code", code.getAuthorizationCode().getTokenValue())
                                    .queryParam("iss", McpTransport.ISSUER);
                            if (code.getState() != null) target.queryParam("state", code.getState());
                            redirect(response, target.build().encode().toUriString());
                        })
                        .errorResponseHandler((request, response, exception) -> {
                            if (exception instanceof OAuth2AuthorizationCodeRequestAuthenticationException e
                                    && e.getAuthorizationCodeRequestAuthentication() != null
                                    && McpTransport.REDIRECT.equals(e.getAuthorizationCodeRequestAuthentication().getRedirectUri())) {
                                var target = UriComponentsBuilder.fromUriString(McpTransport.REDIRECT)
                                        .queryParam("error", e.getError().getErrorCode())
                                        .queryParam("iss", McpTransport.ISSUER);
                                String state = e.getAuthorizationCodeRequestAuthentication().getState();
                                if (state != null) target.queryParam("state", state);
                                redirect(response, target.build().encode().toUriString());
                            } else response.sendError(400);
                        }));
        isolated(http, users);
        http.exceptionHandling(errors -> errors.authenticationEntryPoint((req, res, ex) ->
                redirect(res, McpTransport.ISSUER + LOGIN)));
        return http.build();
    }

    @Bean
    @Order(2)
    public SecurityFilterChain mcpLogin(HttpSecurity http, UserRepository users,
                                       BCryptPasswordEncoder passwords) throws Exception {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setPasswordEncoder(passwords);
        provider.setUserDetailsService(username -> users.findByUsername(username)
                .map(u -> User.withUsername(u.getUsername()).password(u.getPassword())
                        .authorities("ROLE_MCP").disabled(!u.isMcpEnabled() || u.isMustChangePassword()).build())
                .orElseThrow(() -> new UsernameNotFoundException("Unknown user")));

        var success = new SavedRequestAwareAuthenticationSuccessHandler();
        success.setRequestCache(cache());
        success.setDefaultTargetUrl("/oauth-login");
        http.securityMatcher(LOGIN)
                .authenticationManager(new org.springframework.security.authentication.ProviderManager(provider))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .formLogin(form -> form.loginPage(LOGIN).loginProcessingUrl(LOGIN)
                        .successHandler((request, response, authentication) -> {
                            // Separate secure marker prevents an insecure website session from
                            // being sufficient to reuse the OAuth login.
                            byte[] bytes = new byte[32];
                            new java.security.SecureRandom().nextBytes(bytes);
                            String marker = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
                            var user = users.findByUsername(authentication.getName()).orElseThrow();
                            request.getSession().setAttribute("PARDUR_MCP_MARKER", marker);
                            request.getSession().setAttribute("PARDUR_MCP_USERNAME", user.getUsername());
                            request.getSession().setAttribute("PARDUR_MCP_VERSION", user.getMcpAccessVersion());
                            request.getSession().setAttribute("PARDUR_MCP_USER_ID", user.getId());
                            response.addHeader("Set-Cookie",
                                    "PARDUR_MCP_SESSION=" + marker
                                    + "; Path=/oauth2; Secure; HttpOnly; SameSite=Lax");
                            success.onAuthenticationSuccess(request, response, authentication);
                        }).failureUrl(LOGIN + "?error"));
        isolated(http, users);
        return http.build();
    }

    private static HttpSessionRequestCache cache() {
        HttpSessionRequestCache cache = new HttpSessionRequestCache();
        cache.setSessionAttrName("PARDUR_MCP_SAVED_REQUEST");
        cache.setMatchingRequestParameterName(null);
        return cache;
    }

    private static void isolated(HttpSecurity http, UserRepository users) throws Exception {
        var repository = new HttpSessionSecurityContextRepository();
        repository.setSpringSecurityContextKey("PARDUR_MCP_SECURITY_CONTEXT");
        http.securityContext(context -> context.securityContextRepository(repository))
                .requestCache(c -> c.requestCache(cache()))
                .addFilterBefore(new OncePerRequestFilter() {
                    @Override protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                                              FilterChain chain) throws ServletException, IOException {
                        if (!McpTransport.https(request)) { response.sendError(403); return; }
                        // Only Caddy is trusted to assert external HTTPS. Do not apply forwarded
                        // headers globally, because the normal HTTP website still works directly.
                        var wrapped = new HttpServletRequestWrapper(request) {
                            @Override public String getScheme() { return "https"; }
                            @Override public boolean isSecure() { return true; }
                            @Override public int getServerPort() { return 443; }
                            @Override public StringBuffer getRequestURL() {
                                return new StringBuffer(McpTransport.ISSUER + getRequestURI());
                            }
                        };
                        if (request.getRequestURI().equals("/oauth2/authorize")) {
                            var session = request.getSession(false);
                            boolean marker = session != null && request.getCookies() != null
                                    && java.util.Arrays.stream(request.getCookies()).anyMatch(c ->
                                    "PARDUR_MCP_SESSION".equals(c.getName()) && c.getValue().equals(session.getAttribute("PARDUR_MCP_MARKER")));
                            if (marker) {
                                Object username = session.getAttribute("PARDUR_MCP_USERNAME");
                                marker = username instanceof String name && users.findByUsername(name)
                                        .filter(u -> u.isMcpEnabled() && !u.isMustChangePassword()
                                                && u.getId().equals(session.getAttribute("PARDUR_MCP_USER_ID"))
                                                && Long.valueOf(u.getMcpAccessVersion()).equals(session.getAttribute("PARDUR_MCP_VERSION")))
                                        .isPresent();
                            }
                            if (!marker && session != null) session.removeAttribute("PARDUR_MCP_SECURITY_CONTEXT");
                        }
                        if (("/oauth2/authorize".equals(request.getRequestURI()) && "GET".equals(request.getMethod()))
                                || "/oauth2/token".equals(request.getRequestURI())) {
                            String[] resources = request.getParameterValues("resource");
                            if (resources == null || resources.length != 1 || !McpTransport.RESOURCE.equals(resources[0])) {
                                response.sendError(400); return;
                            }
                        }
                        if ("/oauth2/authorize".equals(request.getRequestURI()) && "GET".equals(request.getMethod())
                                && !"S256".equals(request.getParameter("code_challenge_method"))) {
                            response.sendError(400); return;
                        }
                        chain.doFilter(wrapped, response);
                    }
                }, SecurityContextHolderFilter.class);
    }

    private static void redirect(HttpServletResponse response, String location) {
        response.setStatus(302);
        response.setHeader("Location", location);
        response.setHeader("Cache-Control", "no-store");
    }
}