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
