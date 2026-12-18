package com.pardur.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.pardur.model.WikiEntry;
import com.pardur.model.World;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import static org.assertj.core.api.Assertions.assertThat;

class DiscordWikiNotificationServiceTest {
    private final World world = new World();
    private final WikiEntry entry = new WikiEntry();
    private final DiscordWikiNotificationService service =
            new DiscordWikiNotificationService(new ObjectMapper(), "https://example.invalid/webhook", "https://example.invalid");

    @BeforeEach
    void setup() {
        entry.setWorld(world);
        entry.setTitle("Seepferdchen");
        world.setName("Pardur");
        TransactionSynchronizationManager.initSynchronization();
    }

    @AfterEach
    void cleanup() {
        TransactionSynchronizationManager.clearSynchronization();
    }

    @Test
    void sendsOnlyAfterCommitWithoutEnablingMentions() throws Exception {
        var server = com.sun.net.httpserver.HttpServer.create(new java.net.InetSocketAddress("127.0.0.1", 0), 0);
        var received = new java.util.concurrent.atomic.AtomicReference<byte[]>();
        server.createContext("/hook", exchange -> {
            try (exchange) {
                received.set(exchange.getRequestBody().readAllBytes());
                exchange.sendResponseHeaders(204,-1);
            }
        });
        server.start();
        try {
            world.setDiscordWikiCreate(true);
            var mapper = new ObjectMapper();
            var local = new DiscordWikiNotificationService(mapper,
                    "http://127.0.0.1:"+server.getAddress().getPort()+"/hook","https://example.invalid");
            local.notifyAfterCommit(entry,true);
            assertThat(received.get()).isNull();
            TransactionSynchronizationManager.getSynchronizations().getFirst().afterCommit();
            var body = mapper.readTree(received.get());
            assertThat(body.required("content").asText()).contains("Seepferdchen", "Pardur");
            assertThat(body.required("allowed_mentions").required("parse").isEmpty()).isTrue();
        } finally { server.stop(0); }
    }

    @Test
    void defaultsOff() {
        service.notifyAfterCommit(entry, true);
        service.notifyAfterCommit(entry, false);
        assertThat(TransactionSynchronizationManager.getSynchronizations()).isEmpty();
    }

    @Test
    void creationAndUpdateAreIndependent() {
        world.setDiscordWikiCreate(true);
        service.notifyAfterCommit(entry, false);
        assertThat(TransactionSynchronizationManager.getSynchronizations()).isEmpty();
        service.notifyAfterCommit(entry, true);
        assertThat(TransactionSynchronizationManager.getSynchronizations()).hasSize(1);
        world.setDiscordWikiCreate(false);
        world.setDiscordWikiUpdate(true);
        service.notifyAfterCommit(entry, true);
        assertThat(TransactionSynchronizationManager.getSynchronizations()).hasSize(1);
        service.notifyAfterCommit(entry, false);
        assertThat(TransactionSynchronizationManager.getSynchronizations()).hasSize(2);
    }
}
