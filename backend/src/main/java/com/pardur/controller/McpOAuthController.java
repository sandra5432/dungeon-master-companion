package com.pardur.controller;

import com.pardur.security.McpTransport;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/** Discovery and isolated OAuth login page for the Pardur MCP resource. */
@RestController
public class McpOAuthController {
    @GetMapping({"/.well-known/oauth-protected-resource", "/.well-known/oauth-protected-resource/mcp"})
    public Map<String, Object> metadata(HttpServletRequest request) {
        McpTransport.requireHttps(request);
        return Map.of("resource", McpTransport.RESOURCE,
                "authorization_servers", List.of(McpTransport.ISSUER),
                "scopes_supported", List.of(McpTransport.SCOPE),
                "bearer_methods_supported", List.of("header"),
                "resource_name", "Astral Library");
    }

    @GetMapping(value = "/oauth-login", produces = "text/html;charset=UTF-8")
    public ResponseEntity<String> login(HttpServletRequest request) {
        McpTransport.requireHttps(request);
        CsrfToken csrf = (CsrfToken) request.getAttribute(CsrfToken.class.getName());
        String error = request.getParameter("error") == null ? "" :
                "<p role='alert'>Anmeldung fehlgeschlagen oder MCP ist fuer dieses Konto nicht freigegeben.</p>";
        String page = """
                <!doctype html><html lang="de"><meta charset="UTF-8">
                <meta name="viewport" content="width=device-width, initial-scale=1">
                <title>Astral Library – MCP Anmeldung</title>
                <style>body{font:1rem system-ui;background:#111827;color:#f3f4f6;max-width:30rem;margin:12vh auto;padding:24px}input,button{display:block;box-sizing:border-box;width:100%%;padding:12px;margin:8px 0 20px;border-radius:5px}button{background:#e1b96e;color:#171717;font-weight:bold}p{line-height:1.5}</style>
                <h1>Astral Library</h1><p>Melde dich mit deinem Pardur-Konto an, um den MCP-Zugriff zu bestaetigen. Die normale Webseite bleibt davon unberuehrt.</p>
                %s
                <form method="post" action="/oauth-login">
                  <input type="hidden" name="%s" value="%s">
                  <label>Benutzername<input name="username" required autocomplete="username"></label>
                  <label>Passwort<input name="password" type="password" required autocomplete="current-password"></label>
                  <button type="submit">Anmelden</button>
                </form></html>
                """.formatted(error, org.springframework.web.util.HtmlUtils.htmlEscape(csrf.getParameterName()),
                org.springframework.web.util.HtmlUtils.htmlEscape(csrf.getToken()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header("Referrer-Policy", "no-referrer").body(page);
    }
}