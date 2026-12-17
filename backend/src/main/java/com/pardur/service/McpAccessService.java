package com.pardur.service;

import com.pardur.model.User;
import com.pardur.repository.UserRepository;
import com.pardur.security.PardurUserDetails;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

/** Issues and verifies dedicated, revocable MCP credentials. */
@Service
public class McpAccessService {
    private final UserRepository users;
    private final SecureRandom random = new SecureRandom();

    public McpAccessService(UserRepository users) { this.users = users; }

    /** Rotates the credential of an enabled account; the plaintext is returned only once. */
    @Transactional
    public String issue(Integer id) {
        User user = enabled(users.findById(id).orElse(null));
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        user.setMcpTokenHash(hash(token));
        return token;
    }

    /** Revokes the account's current credential. */
    @Transactional
    public void revoke(Integer id) {
        users.findById(id).ifPresent(User::revokeMcpAccess);
    }

    /** Resolves a bearer token against current account permissions, never a cached session. */
    @Transactional(readOnly = true)
    public Authentication authenticate(String header) {
        if (header == null || !header.matches("Bearer [A-Za-z0-9_-]{43}"))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        User u = enabled(users.findByMcpTokenHash(hash(header.substring(7)))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED)));
        return authentication(u);
    }

    /** Re-resolves a user for OAuth using the version bound to the original grant. */
    @Transactional(readOnly = true)
    public Authentication authenticateOAuth(String username, long version) {
        User u = enabled(users.findByUsername(username).orElse(null));
        if (u.getMcpAccessVersion() != version)
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return authentication(u);
    }

    private Authentication authentication(User u) {
        var roles = List.of(new SimpleGrantedAuthority("ROLE_" + u.getRole()));
        var details = new PardurUserDetails(u.getId(), u.getUsername(), null, u.getRole(),
                u.getColorHex(), false, roles);
        return UsernamePasswordAuthenticationToken.authenticated(details, null, roles);
    }

    private User enabled(User u) {
        if (u == null || !u.isMcpEnabled() || u.isMustChangePassword())
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "MCP access not enabled");
        return u;
    }

    private static String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) { throw new IllegalStateException(e); }
    }
}