package com.pardur.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.pardur.dto.request.CreateWikiEntryRequest;
import com.pardur.dto.request.UpdateWikiEntryRequest;
import com.pardur.model.WikiEntryType;
import com.pardur.security.PardurUserDetails;
import com.pardur.service.McpAccessService;
import com.pardur.service.McpOAuthAuthorizations;
import com.pardur.security.McpTransport;
import com.pardur.service.WikiService;
import com.pardur.service.WikiImageService;
import com.pardur.service.McpFileDownloader;
import com.pardur.service.WorldService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Validator;
import org.springframework.http.*;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Stateless MCP Streamable HTTP endpoint for local clients and OAuth over trusted HTTPS. */
@RestController
public class McpController {
    private final McpAccessService access;
    private final McpOAuthAuthorizations oauth;
    private final WikiService wiki;
    private final WorldService worlds;
    private final WikiImageService images;
    private final McpFileDownloader downloader;
    private final ObjectMapper mapper;
    private final Validator validator;
    private final McpWidgetDiagnostics diagnostics;

    public McpController(McpAccessService access, McpOAuthAuthorizations oauth, WikiService wiki, WorldService worlds,
                         ObjectMapper mapper, Validator validator, WikiImageService images, McpFileDownloader downloader,
                         McpWidgetDiagnostics diagnostics) {
        this.diagnostics = diagnostics;
        this.access = access; this.oauth = oauth; this.wiki = wiki; this.worlds = worlds;
        this.mapper = mapper; this.validator = validator; this.images = images; this.downloader = downloader;
    }

    /** Creates a dedicated token through the existing account login. */
    @PostMapping("/api/mcp/token")
    public ResponseEntity<?> issue(HttpServletRequest request, Authentication auth) {
        local(request);
        if (!"1".equals(request.getHeader("X-Pardur-MCP")))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (!(auth.getPrincipal() instanceof PardurUserDetails user))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(Map.of("token", access.issue(user.getUserId())));
    }

    /** Revokes the current account token. */
    @DeleteMapping("/api/mcp/token")
    public ResponseEntity<Void> revoke(HttpServletRequest request, Authentication auth) {
        local(request);
        if (!"1".equals(request.getHeader("X-Pardur-MCP")))
            throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        if (!(auth.getPrincipal() instanceof PardurUserDetails user))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED);
        access.revoke(user.getUserId());
        return ResponseEntity.noContent().build();
    }

    /** Accepts MCP JSON-RPC messages over stateless HTTP, using only dedicated bearer credentials. */
    @PostMapping(value = "/mcp", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<?> rpc(HttpServletRequest request, @RequestBody JsonNode msg) {
        String operation = switch (msg.path("method").asText()) {
            case "resources/read" -> "resource";
            case "tools/call" -> switch (msg.path("params").path("name").asText()) {
                case "choose_wiki_image" -> "picker";
                case "attach_wiki_image" -> "upload";
                default -> null;
            };
            default -> null;
        };
        if (operation == null) return dispatch(request, msg, null);
        var trace = new ImageTrace();
        long start = System.nanoTime();
        McpWidgetDiagnostics.LOG.info("MCP_IMAGE request={} operation={} stage=start", trace.id, operation);
        try {
            return dispatch(request, msg, trace);
        } finally {
            McpWidgetDiagnostics.LOG.info("MCP_IMAGE request={} operation={} stage={} outcome={} elapsedMs={} articleId={}",
                    trace.id, operation, trace.stage, trace.outcome, (System.nanoTime() - start) / 1_000_000, trace.articleId);
        }
    }

    private static final class ImageTrace {
        final String id = java.util.UUID.randomUUID().toString().substring(0, 12);
        String stage = "auth";
        Integer articleId;
        String outcome = "error";
    }

    private ResponseEntity<?> dispatch(HttpServletRequest request, JsonNode msg, ImageTrace trace) {
        Authentication auth;
        try { auth = authenticate(request); }
        catch (ResponseStatusException e) {
            if (trace != null) trace.outcome = "http_" + e.getStatusCode().value();
            return ResponseEntity.status(e.getStatusCode()).header("WWW-Authenticate", challenge()).build();
        }
        if (trace != null) trace.stage = "rpc";
        if (!msg.isObject() || !"2.0".equals(msg.path("jsonrpc").asText()) || !msg.path("method").isTextual())
            return error(msg, -32600, "Invalid request");
        String method = msg.path("method").asText();
        if (!msg.has("id")) return ResponseEntity.accepted().build();
        JsonNode params = msg.path("params");
        try {
            Object result = switch (method) {
                case "initialize" -> Map.of("protocolVersion", protocol(params),
                        "instructions", McpImageWidget.IMAGE_SOURCE,
                        "capabilities", Map.of("tools", Map.of(), "resources", Map.of()), "serverInfo", Map.of("name", "pardur", "version", "1.0"));
                case "resources/list" -> McpImageWidget.list();
                case "resources/read" -> {
                    trace.stage = "resource_v6";
                    var widget = McpImageWidget.read(params.path("uri").asText(), trace.id,
                            McpTransport.https(request) ? diagnostics : null);
                    trace.outcome = "ok";
                    yield widget;
                }
                case "ping" -> Map.of();
                case "tools/list" -> Map.of("tools", tools());
                case "tools/call" -> call(params, auth, trace);
                default -> null;
            };
            return result == null ? error(msg, -32601, "Method not found")
                    : ResponseEntity.ok(Map.of("jsonrpc", "2.0", "id", msg.get("id"), "result", result));
        } catch (Exception e) {
            return error(msg, -32602, "Invalid parameters or inaccessible resource");
        }
    }

    /** Stateless server does not offer a standalone SSE stream. */
    @GetMapping("/mcp")
    public ResponseEntity<Void> stream(HttpServletRequest request) {
        try { authenticate(request); }
        catch (ResponseStatusException e) {
            return ResponseEntity.status(e.getStatusCode()).header("WWW-Authenticate", challenge()).build();
        }
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).build();
    }

    private Authentication authenticate(HttpServletRequest request) {
        if (McpTransport.https(request)) {
            if (request.getHeader("Origin") != null && !McpTransport.ISSUER.equals(request.getHeader("Origin")))
                throw new ResponseStatusException(HttpStatus.FORBIDDEN);
            return oauth.authenticate(request.getHeader("Authorization"));
        }
        local(request);
        return access.authenticate(request.getHeader("Authorization"));
    }

    private static String challenge() {
        return "Bearer resource_metadata=\"" + McpTransport.METADATA + "\", scope=\"" + McpTransport.SCOPE + "\"";
    }

    private static void local(HttpServletRequest r) {
        // Do not trust forwarded headers; this endpoint is not exposed through a reverse proxy.
        if (!List.of("127.0.0.1", "::1", "0:0:0:0:0:0:0:1").contains(r.getRemoteAddr())
                || !List.of("localhost", "127.0.0.1", "::1", "[::1]", "0:0:0:0:0:0:0:1").contains(r.getServerName())
                || r.getHeader("Origin") != null || r.getHeader("Forwarded") != null
                || r.getHeader("X-Forwarded-For") != null)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Local MCP access only");
    }

    private static String protocol(JsonNode params) {
        String requested = params.path("protocolVersion").asText();
        return List.of("2025-03-26", "2025-06-18", "2025-11-25").contains(requested)
                ? requested : "2025-06-18";
    }

    private ResponseEntity<?> error(JsonNode msg, int code, String message) {
        return ResponseEntity.ok(Map.of("jsonrpc", "2.0", "id", msg.path("id").isMissingNode()
                ? mapper.nullNode() : msg.path("id"), "error", Map.of("code", code, "message", message)));
    }

    private Object call(JsonNode params, Authentication auth, ImageTrace trace) {
        JsonNode a = params.path("arguments");
        try {
            if ("choose_wiki_image".equals(params.path("name").asText())) {
                trace.stage = "access";
                int entryId = id(a, "id");
                images.requireUploadAccess(entryId, auth);
                trace.articleId = entryId;
                trace.stage = "picker_response";
                var picker = McpImageWidget.open(wiki.get(entryId, auth), a.path("caption").asText(""));
                trace.outcome = "ok";
                return picker;
            }
            Object data = switch (params.path("name").asText()) {
                case "list_worlds" -> worlds.getAllWorlds(auth).stream()
                        .map(w -> Map.of("id", w.getId(), "name", w.getName(), "wikiEnabled", w.isWikiEnabled())).toList();
                case "list_wiki_entries" -> wiki.list(id(a, "worldId"), a.path("query").asText(null), auth);
                case "get_wiki_entry" -> wiki.get(id(a, "id"), auth);
                case "create_wiki_entry" -> wiki.create(valid(a, CreateWikiEntryRequest.class), auth);
                case "update_wiki_entry" -> {
                    var body = ((com.fasterxml.jackson.databind.node.ObjectNode) a).deepCopy();
                    body.remove("id");
                    yield wiki.update(id(a, "id"), valid(body, UpdateWikiEntryRequest.class), auth);
                }
                case "attach_wiki_image" -> {
                    trace.stage = "access";
                    int entryId = id(a, "id");
                    images.requireUploadAccess(entryId, auth);
                    trace.articleId = entryId;
                    trace.stage = "validation";
                    if (!List.of("chat", "attachment").contains(a.path("source").asText()))
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, McpImageWidget.IMAGE_SOURCE);
                    JsonNode file = a.path("file");
                    if (file.isMissingNode() || file.isNull()) {
                        trace.stage = "file_missing";
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                                "IMAGE_FILE_MISSING: The connector supplied no file. Nothing saved.");
                    }
                    if (!file.isObject() || !file.path("file_id").isTextual()
                            || file.path("file_id").asText().isBlank() || !file.path("download_url").isTextual()
                            || file.path("download_url").asText().isBlank()) {
                        trace.stage = "file_invalid";
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                                "IMAGE_FILE_INVALID: Expected non-empty file_id and download_url. Nothing saved.");
                    }
                    String caption = a.path("caption").asText(null);
                    if (caption != null && caption.length() > 255)
                        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Caption exceeds 255 characters");
                    byte[] bytes;
                    trace.stage = "download";
                    try { bytes = downloader.download(file.path("download_url").asText(), 10 * 1024 * 1024); }
                    catch (ResponseStatusException e) {
                        throw new ResponseStatusException(e.getStatusCode(), "IMAGE_DOWNLOAD_FAILED: " + e.getReason());
                    }
                    trace.stage = "store";
                    var attached = images.uploadFromChat(entryId, bytes, caption, auth);
                    trace.stage = "stored";
                    yield Map.of("entryId", entryId, "image", attached.image(), "fileName", attached.fileName(),
                            "contentType", "image/webp");
                }
                default -> throw new IllegalArgumentException("Unknown tool");
            };
            var content = List.of(Map.of("type", "text", "text", mapper.writeValueAsString(data)));
            if (trace != null) {
                trace.outcome = "ok";
                return Map.of("content", content, "structuredContent", data);
            }
            return Map.of("content", content);
        } catch (ResponseStatusException e) {
            if (trace != null) trace.outcome = "http_" + e.getStatusCode().value();
            return Map.of("isError", true, "content", List.of(Map.of("type", "text",
                    "text", e.getReason() != null ? e.getReason() : "Request denied.")));
        } catch (Exception e) {
            if (trace != null) trace.outcome = e.getClass().getSimpleName();
            return Map.of("isError", true, "content", List.of(Map.of("type", "text",
                    "text", "Tool failed: invalid arguments or insufficient permissions.")));
        }
    }

    private <T> T valid(JsonNode args, Class<T> type) throws Exception {
        T dto = mapper.treeToValue(args, type);
        if (!validator.validate(dto).isEmpty()) throw new IllegalArgumentException();
        return dto;
    }

    private int id(JsonNode args, String key) {
        JsonNode value = args.path(key);
        if (!value.isIntegralNumber() || !value.canConvertToInt() || value.intValue() <= 0)
            throw new IllegalArgumentException();
        return value.intValue();
    }

    private static List<Map<String,Object>> tools() {
        var id = Map.of("type", "integer", "minimum", 1);
        var text = Map.of("type", "string");
        var type = Map.of("type", "string", "enum", Arrays.stream(WikiEntryType.values()).map(Enum::name).toList());
        return List.of(
            tool("list_worlds", "List readable Pardur worlds", Map.of(), List.of(), true),
            tool("list_wiki_entries", "Search wiki entries in a readable world", Map.of("worldId", id, "query", text), List.of("worldId"), true),
            tool("get_wiki_entry", "Read one wiki entry", Map.of("id", id), List.of("id"), true),
            tool("create_wiki_entry", "Create a wiki entry in an editable world",
                    Map.of("worldId", id, "title", text, "type", type, "body", text, "parentId", id),
                    List.of("worldId", "title", "type"), false),
            tool("update_wiki_entry", "Replace wiki entry fields; provide the complete desired title, type, body and parent",
                    Map.of("id", id, "title", text, "type", type, "body", text, "parentId", id),
                    List.of("id", "title", "type", "body"), false),
            McpImageWidget.imageTool(id, text), McpImageWidget.picker(id, text));
    }

    static Map<String,Object> tool(String name, String description, Map<String,?> properties,
                                           List<String> required, boolean readOnly) {
        return Map.of("name", name, "description", description,
                "inputSchema", Map.of("type", "object", "properties", properties, "required", required),
                "securitySchemes", List.of(Map.of("type", "oauth2", "scopes", List.of(McpTransport.SCOPE))),
                "_meta", Map.of("securitySchemes", List.of(Map.of("type", "oauth2", "scopes", List.of(McpTransport.SCOPE)))),
                "annotations", Map.of("readOnlyHint", readOnly, "destructiveHint", !readOnly, "openWorldHint", false));
    }
}
