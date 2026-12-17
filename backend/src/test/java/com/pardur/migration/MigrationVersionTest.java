package com.pardur.migration;

import org.flywaydb.core.api.MigrationVersion;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

class MigrationVersionTest {
    @Test
    void versionedScriptsHaveUniqueFlywayVersions() throws IOException {
        Map<MigrationVersion, Path> scripts = new TreeMap<>();
        try (var files = Files.walk(Path.of("src/main/resources/db/migration"))) {
            for (Path path : files.filter(Files::isRegularFile).sorted().toList()) {
                String name = path.getFileName().toString();
                if (!name.startsWith("V") || !name.endsWith(".sql")) continue;
                int separator = name.indexOf("__");
                assertTrue(separator > 1, () -> "Invalid migration name: " + name);
                var version = MigrationVersion.fromVersion(name.substring(1, separator));
                Path previous = scripts.putIfAbsent(version, path);
                assertNull(previous, () -> "Duplicate Flyway version " + version + ": " + previous + " and " + path);
            }
        }
        assertFalse(scripts.isEmpty(), "No versioned migrations found");
    }
}
