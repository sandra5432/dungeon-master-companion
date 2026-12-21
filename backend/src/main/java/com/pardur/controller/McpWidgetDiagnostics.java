package com.pardur.controller;

import com.pardur.security.McpTransport;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.regex.Pattern;

/** Best-effort signals from the sandbox, independent of the MCP handshake. */
@RestController
public class McpWidgetDiagnostics {
    static final Logger LOG = LoggerFactory.getLogger("com.pardur.mcp.image");
    private static final Pattern REPORT = Pattern.compile(
            "([0-9a-f-]{36}) ([0-9a-f]{12}) ([a-z_]{2,32}) ([0-9]{1,8})(?: ([01]{6}))?");
    private final LinkedHashMap<String, Ticket> tickets = new LinkedHashMap<>();

    private enum Event {
        boot, init_sent, init_pending, init_reply, initialized, init_error, init_timeout,
        early_result, invalid_article, article, article_timeout, no_files, ready, local_only,
        capabilities, choose, library_open, file_url, decode, preview, selection_error,
        submit, rejected, saved, uncertain, file_error, cancelled
    }

    @org.springframework.context.event.EventListener(org.springframework.boot.context.event.ApplicationReadyEvent.class)
    public void ready() {
        LOG.info("MCP_IMAGE server_ready widget=v6 diagnostics=enabled");
    }

    private static String flag(String flags, int index) {
        return flags.charAt(index) == '1' ? "JA" : "NEIN";
    }

    private static final class Ticket {
        final Instant expires = Instant.now().plusSeconds(3600);
        final String resource;
        int remaining = 128;
        Ticket(String resource) { this.resource = resource; }
    }

    synchronized String issue(String resource) {
        if (tickets.size() >= 512) tickets.remove(tickets.keySet().iterator().next());
        String key = UUID.randomUUID().toString();
        tickets.put(key, new Ticket(resource));
        return key;
    }

    // Never parse arbitrary JSON, reflect input, or grant access to application data.
    @PostMapping(value = "/mcp/widget-events", consumes = "text/plain")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void receive(HttpServletRequest request) throws IOException {
        if (!McpTransport.https(request) || request.getContentLengthLong() < 1
                || request.getContentLengthLong() > 96) return;
        var match = REPORT.matcher(new String(request.getInputStream().readNBytes(97), StandardCharsets.US_ASCII));
        if (!match.matches()) return;
        Event event;
        try { event = Event.valueOf(match.group(3)); }
        catch (IllegalArgumentException ignored) { return; }
        String flags = match.group(5);
        if ((event == Event.capabilities) != (flags != null)) return;
        Ticket ticket;
        synchronized (this) {
            ticket = tickets.get(match.group(1));
            if (ticket == null || !Instant.now().isBefore(ticket.expires) || ticket.remaining == 0) return;
            ticket.remaining--;
        }
        if (flags != null) {
            String diagnosis = flags.charAt(0) == '0' ? "OPENAI_FEHLT"
                    : flags.charAt(1) == '0' ? "BIBLIOTHEK_FEHLT"
                    : flags.charAt(2) == '0' ? "DATEILINK_FEHLT"
                    : flags.endsWith("00") ? "TOOL_AUFRUF_FEHLT" : "BIBLIOTHEK_VERFUEGBAR";
            LOG.info("MCP_IMAGE resource={} client={} elapsedMs={} status={} window.openai={} selectFiles={} "
                            + "getFileDownloadUrl={} uploadFile={} callTool={} mcpBridge={}",
                    ticket.resource, match.group(2), match.group(4), diagnosis, flag(flags,0), flag(flags,1),
                    flag(flags,2), flag(flags,3), flag(flags,4), flag(flags,5));
            return;
        }
        LOG.info("MCP_IMAGE resource={} client={} event={} elapsedMs={}",
                ticket.resource, match.group(2), event, match.group(4));
    }
}
