package com.pardur.migration;

import org.junit.jupiter.api.Test;
import java.sql.DriverManager;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.assertj.core.api.Assertions.assertThat;

class V30McpMigrationTest {
    @Test
    void existingAndNewUsersStartAtVersionZero() throws Exception {
        try (var connection = DriverManager.getConnection("jdbc:h2:mem:mcpVersion;MODE=MySQL", "sa", "");
             var statement = connection.createStatement()) {
            statement.execute("CREATE TABLE users (id INT PRIMARY KEY)");
            statement.execute("INSERT INTO users VALUES (1)");
            statement.execute(Files.readString(Path.of("src/main/resources/db/migration/V30__mcp_access_version.sql")).trim());
            statement.execute("INSERT INTO users (id) VALUES (2)");
            try (var rows = statement.executeQuery("SELECT mcp_access_version FROM users ORDER BY id")) {
                assertThat(rows.next()).isTrue();
                assertThat(rows.getLong(1)).isZero();
                assertThat(rows.next()).isTrue();
                assertThat(rows.getLong(1)).isZero();
            }
        }
    }
}