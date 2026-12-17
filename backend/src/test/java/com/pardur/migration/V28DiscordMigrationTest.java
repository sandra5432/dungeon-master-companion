package com.pardur.migration;

import org.junit.jupiter.api.Test;
import java.sql.DriverManager;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.assertj.core.api.Assertions.assertThat;

class V28DiscordMigrationTest {
    @Test
    void existingAndNewWorldsDefaultToOff() throws Exception {
        try (var conn = DriverManager.getConnection("jdbc:h2:mem:discordMigration;MODE=MySQL", "sa", "");
             var st = conn.createStatement()) {
            st.execute("CREATE TABLE worlds (id INT PRIMARY KEY, name VARCHAR(100))");
            st.execute("INSERT INTO worlds VALUES (1, 'Pardur')");
            for (String sql : Files.readString(Path.of("src/main/resources/db/migration/V28__world_discord_notifications.sql")).split(";")) {
                if (!sql.isBlank()) st.execute(sql);
            }
            st.execute("INSERT INTO worlds (id, name) VALUES (2, 'Faerun')");
            try (var rs = st.executeQuery("SELECT * FROM worlds ORDER BY id")) {
                for (int i = 1; i <= 2; i++) {
                    assertThat(rs.next()).isTrue();
                    assertThat(rs.getInt("id")).isEqualTo(i);
                    assertThat(rs.getBoolean("discord_wiki_create")).isFalse();
                    assertThat(rs.getBoolean("discord_wiki_update")).isFalse();
                }
            }
        }
    }
}
