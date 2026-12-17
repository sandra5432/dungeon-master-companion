package com.pardur.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pardur.model.WikiEntry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/** Sends opt-in wiki notifications to Discord only after a successful database commit. */
@Service
public class DiscordWikiNotificationService {
    private static final Logger log = LoggerFactory.getLogger(DiscordWikiNotificationService.class);
    private final ObjectMapper mapper;
    private final String webhook;
    private final String baseUrl;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build();

    public DiscordWikiNotificationService(ObjectMapper mapper,
            @Value("${app.discord.webhook-url:}") String webhook,
            @Value("${app.discord.public-base-url}") String baseUrl) {
        this.mapper = mapper;
        this.webhook = webhook;
        this.baseUrl = baseUrl.replaceAll("/+$", "");
    }

    /** Registers a notification for the current wiki write, if enabled in that world. */
    public void notifyAfterCommit(WikiEntry entry, boolean created) {
        var world = entry.getWorld();
        if (!(created ? world.isDiscordWikiCreate() : world.isDiscordWikiUpdate())) return;
        if (webhook.isBlank()) {
            log.warn("Discord wiki notification skipped: webhook not configured");
            return;
        }
        String message = "Artikel " + entry.getTitle() + " wurde in Welt " + world.getName()
                + (created ? " angelegt" : " bearbeitet")
                + "\n<" + baseUrl + "/world/" + world.getId() + "/wiki/" + entry.getId() + ">";
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                send(message);
            }
        });
    }

    private void send(String message) {
        try {
            String body = mapper.writeValueAsString(Map.of(
                    "content", message, "allowed_mentions", Map.of("parse", List.of())));
            HttpRequest request = HttpRequest.newBuilder(URI.create(webhook))
                    .timeout(Duration.ofSeconds(5))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            int status = client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
            if (status < 200 || status >= 300) log.warn("Discord wiki notification failed: HTTP {}", status);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            log.warn("Discord wiki notification interrupted");
        } catch (Exception ex) {
            log.warn("Discord wiki notification failed: {}", ex.getClass().getSimpleName());
        }
    }
}
