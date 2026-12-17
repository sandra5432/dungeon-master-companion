package com.pardur.service;

import com.pardur.repository.UserRepository;
import com.pardur.security.McpTransport;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.server.authorization.OAuth2TokenType;
import org.springframework.security.oauth2.server.authorization.JdbcOAuth2AuthorizationService;
import org.springframework.security.oauth2.server.authorization.OAuth2Authorization;
import org.springframework.security.oauth2.server.authorization.OAuth2AuthorizationService;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

/** Delegates OAuth grant handling to Spring and binds grants to the current Pardur access version. */
@Service
public class McpOAuthAuthorizations implements OAuth2AuthorizationService {
    private static final String VERSION = "pardur.mcp.version";
    private static final String USER_ID = "pardur.mcp.userId";
    private final JdbcOAuth2AuthorizationService delegate;
    private final UserRepository users;
    private final McpAccessService access;

    public McpOAuthAuthorizations(UserRepository users, McpAccessService access,
            org.springframework.jdbc.core.JdbcTemplate jdbc,
            org.springframework.security.oauth2.server.authorization.client.RegisteredClientRepository clients) {
        this.delegate = new JdbcOAuth2AuthorizationService(jdbc, clients);
        this.users = users;
        this.access = access;
    }

    @Override
    public void save(OAuth2Authorization authorization) {
        String version = authorization.getAttribute(VERSION);
        var user = users.findByUsername(authorization.getPrincipalName())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN));
        if (!user.isMcpEnabled() || user.isMustChangePassword()
                || (version != null && (!version.equals(Long.toString(user.getMcpAccessVersion()))
                    || !user.getId().toString().equals(authorization.getAttribute(USER_ID)))))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        delegate.save(OAuth2Authorization.from(authorization)
                .attribute(VERSION, Long.toString(user.getMcpAccessVersion())).attribute(USER_ID, user.getId().toString()).build());
    }

    @Override public void remove(OAuth2Authorization authorization) { delegate.remove(authorization); }
    @Override public OAuth2Authorization findById(String id) { return active(delegate.findById(id)); }
    @Override public OAuth2Authorization findByToken(String token, OAuth2TokenType type) {
        return active(delegate.findByToken(token, type));
    }

    /** Checks expiration, the granted MCP scope and the user's live database permissions. */
    public Authentication authenticate(String header) {
        if (header == null || !header.matches("Bearer [A-Za-z0-9._~+/-]{32,512}={0,2}"))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        var grant = findByToken(header.substring(7), OAuth2TokenType.ACCESS_TOKEN);
        if (grant == null || grant.getAccessToken() == null || !grant.getAccessToken().isActive()
                || !grant.getAuthorizedScopes().contains(McpTransport.SCOPE))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        String version = grant.getAttribute(VERSION);
        return access.authenticateOAuth(grant.getPrincipalName(), Long.parseLong(version));
    }

    private OAuth2Authorization active(OAuth2Authorization grant) {
        if (grant == null) return null;
        String version = grant.getAttribute(VERSION);
        if (version == null) return null;
        return users.findByUsername(grant.getPrincipalName())
                .filter(u -> u.isMcpEnabled() && !u.isMustChangePassword() && Long.toString(u.getMcpAccessVersion()).equals(version) && u.getId().toString().equals(grant.getAttribute(USER_ID)))
                .map(u -> grant).orElse(null);
    }
}