package com.pardur.migration;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;

/** Opens a separate scratch schema per migration in the local MariaDB lab. */
final class MigrationDatabase {
    private MigrationDatabase() {}

    static Connection open(String schema, String h2Url) throws SQLException {
        String port = System.getenv("PARDUR_LAB_PORT");
        if (port == null) {
            return DriverManager.getConnection(h2Url, "sa", "");
        }
        int number = Integer.parseInt(port);
        if (number < 33060 || number >= 34060 || !schema.matches("v[0-9]+")) {
            throw new IllegalArgumentException("Invalid lab target");
        }
        return DriverManager.getConnection("jdbc:mysql://127.0.0.1:" + number + "/lab_" + schema
                + "?useSSL=false", "root", System.getenv("MYSQL_PWD"));
    }
}
