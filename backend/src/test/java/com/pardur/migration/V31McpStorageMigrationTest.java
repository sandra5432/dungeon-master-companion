package com.pardur.migration;

import org.junit.jupiter.api.Test;
import java.sql.DriverManager;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.assertj.core.api.Assertions.assertThat;

class V31McpStorageMigrationTest {
    @Test
    void createsSeparateOAuthTablesWithoutChangingUsers() throws Exception {
        try (var c = DriverManager.getConnection("jdbc:h2:mem:mcpStorage;MODE=MySQL", "sa", "");
             var s = c.createStatement()) {
            s.execute("CREATE TABLE users (id INT PRIMARY KEY)");
            s.execute("INSERT INTO users VALUES (42)");
            for (String sql : Files.readString(Path.of("src/main/resources/db/migration/V31__mcp_oauth_storage.sql")).split(";"))
                if (!sql.isBlank()) s.execute(sql);
            for (String table : new String[]{"oauth2_registered_client", "oauth2_authorization", "oauth2_authorization_consent"}) {
                try (var rows = s.executeQuery("SELECT COUNT(*) FROM " + table)) {
                    assertThat(rows.next()).isTrue();
                    assertThat(rows.getInt(1)).isZero();
                }
            }
            try (var rows = s.executeQuery("SELECT id FROM users")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getInt(1)).isEqualTo(42);
            }
        }
    }
}