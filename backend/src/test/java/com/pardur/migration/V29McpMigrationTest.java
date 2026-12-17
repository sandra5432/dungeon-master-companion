package com.pardur.migration;

import org.junit.jupiter.api.Test;
import java.sql.DriverManager;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.assertj.core.api.Assertions.assertThat;

class V29McpMigrationTest {
    @Test
    void existingAndNewUsersDefaultToOff() throws Exception {
        try (var conn = DriverManager.getConnection("jdbc:h2:mem:mcpMigration;MODE=MySQL", "sa", "");
             var st = conn.createStatement()) {
            st.execute("CREATE TABLE users (id INT PRIMARY KEY, username VARCHAR(50))");
            st.execute("INSERT INTO users VALUES (1, 'existing')");
            for (String sql : Files.readString(Path.of("src/main/resources/db/migration/V29__user_mcp_access.sql")).split(";"))
                if (!sql.isBlank()) st.execute(sql);
            st.execute("INSERT INTO users (id, username) VALUES (2, 'new')");
            try (var rs = st.executeQuery("SELECT * FROM users ORDER BY id")) {
                for (int i = 1; i <= 2; i++) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getBoolean("mcp_enabled")).isFalse();
                    assertThat(rs.getString("mcp_token_hash")).isNull();
                }
            }
        }
    }
}