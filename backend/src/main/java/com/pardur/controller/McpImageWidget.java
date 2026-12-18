package com.pardur.controller;

import com.pardur.dto.response.WikiEntryDto;
import com.pardur.security.McpTransport;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Authenticated MCP Apps resource and image tool descriptors. */
final class McpImageWidget {
    private static final String URI = "ui://pardur/wiki-image-v3.html";
    private static final String MIME = "text/html;profile=mcp-app";
    static final String FALLBACK = "If direct image handoff is unavailable or failed before upload, "
            + "call choose_wiki_image with the same entry id and caption. Never retry an uncertain write. ";

    private McpImageWidget() {}

    static Map<String,?> list() {
        return Map.of("resources", List.of(Map.of("uri", URI, "name", "Pardur Wiki", "mimeType", MIME)));
    }

    static Map<String,?> read(String uri) throws IOException {
        if (!URI.equals(uri)) throw new IllegalArgumentException();
        var html = new ClassPathResource("mcp/wiki-image.html").getContentAsString(StandardCharsets.UTF_8);
        var csp = Map.of("connectDomains", List.of(), "resourceDomains",
                List.of("https://*.oaiusercontent.com", "https://oaiusercontent.com", "https://chatgpt.com"));
        return Map.of("contents", List.of(Map.of("uri", URI, "mimeType", MIME, "text", html,
                "_meta", Map.of("ui", Map.of("csp", csp, "prefersBorder", true)))));
    }

    static Map<String,Object> picker(Map<String,?> id, Map<String,?> text) {
        var tool = new LinkedHashMap<>(McpController.tool("choose_wiki_image",
                "Open the ChatGPT image library picker for a wiki article without uploading. " + FALLBACK
                + " Also use if a file cannot be staged in the workspace or the user requests the picker.",
                Map.of("id", id, "caption", text), List.of("id"), true));
        tool.put("_meta", Map.of("securitySchemes", tool.get("securitySchemes"),
                "ui", Map.of("resourceUri", URI), "openai/outputTemplate", URI));
        return tool;
    }

    static Map<String,?> open(WikiEntryDto entry, String caption) {
        if (caption.length() > 255) throw new IllegalArgumentException();
        return Map.of("structuredContent", Map.of("id", entry.getId(), "title", entry.getTitle(),
                        "world", entry.getWorldName(), "caption", caption),
                "content", List.of(Map.of("type", "text", "text",
                        "Image picker opened. No image uploaded. Wait for the user to confirm in the widget.")));
    }

    static final String IMAGE_SOURCE = "Before attaching a wiki image ask which source to use: "
            + "an existing image in this chat (chat) or a new file (attachment). Wait for the user's choice "
            + "unless already explicit. For 'im Chat' use the requested existing image, including a generated one. " + FALLBACK;

    static Map<String,Object> imageTool(Map<String,?> id, Map<String,?> text) {
        var file = Map.of("type", "object", "properties", Map.of("download_url", text, "file_id", text,
                "mime_type", text, "file_name", text), "required", List.of("download_url", "file_id"),
                "additionalProperties", false);
        var result = new LinkedHashMap<>(McpController.tool("attach_wiki_image",
                "Attach an image (max 10 MB) to an existing wiki entry as WebP, preserving text and images. "
                + IMAGE_SOURCE + "Pardur names it from the article title and upload timestamp. Report the returned fileName. "
                + "Do not ask the user to download and re-upload it. If several images match, ask which one. "
                + "Never invent file IDs or URLs.",
                Map.of("id", id, "caption", text, "file", file, "source",
                        Map.of("type", "string", "enum", List.of("chat", "attachment"),
                                "description", "Source explicitly chosen by the user")),
                List.of("id", "source", "file"), false));
        result.put("_meta", Map.of("securitySchemes", List.of(Map.of("type", "oauth2", "scopes", List.of(McpTransport.SCOPE))),
                "openai/fileParams", List.of("file"), "openai/widgetAccessible", true,
                "ui", Map.of("visibility", List.of("model", "app"))));
        result.put("annotations", Map.of("readOnlyHint", false, "destructiveHint", false, "openWorldHint", true));
        return result;
    }

}
