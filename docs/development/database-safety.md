# Database verification record

## Production observation, 2026-12-17

HeidiSQL showed MariaDB 10.5.8, schema `item_management`, server charset
`utf8`, collation `utf8_general_ci` and `explicit_defaults_for_timestamp=OFF`.
Global and HeidiSQL session modes matched:

```text
NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_AUTO_CREATE_USER
```

History showed baseline 0 and successful V1–V31. V28 is Discord, V29–V31
are MCP access, revocation and OAuth storage. Check these settings again,
including effective JDBC session values, before every migration. The JDBC
driver and Hibernate dialect names do not identify the actual server.

### Production JDBC check, 2026-12-17

The operator's screenshot of [check-pardur-db.bat](../../check-pardur-db.bat)
confirmed all V31 comparison values above, including baseline 0. The check
used a separate read-only diagnostic connection with MySQL Connector/J 8.3.0
from the server JAR. Its session SQL mode matched the local MariaDB lab.

```text
STRICT_TRANS_TABLES,NO_ZERO_IN_DATE,NO_ZERO_DATE,ERROR_FOR_DIVISION_BY_ZERO,NO_AUTO_CREATE_USER
```

The operator plans to keep these settings unchanged. Preserve server charset
`utf8` and collation `utf8_general_ci` as the local test reference. Compare
future checks against this record. The diagnostic did not start Pardur or
run Flyway and does not grant release approval.

## Local Windows check

Use Java 21 with java and jar on PATH. The [isolated check](../../scripts/test-mariadb.cjs)
expects a freshly tested backend JAR, a verified Windows x64
[MariaDB 10.5.8 archive](https://archive.mariadb.org/mariadb-10.5.8/winx64-packages/)
and its extracted directory under `target/maria1058/`. Verify the ZIP against
the publisher's SHA-256 before extraction into a new directory. The script
also checks the ZIP hash. Keep the extracted binaries trusted and unchanged.

Run `node scripts/test-mariadb.cjs` from the project root. Each run creates
a disposable loopback-only instance in a new probe directory. It tests a
fresh database and builds separate V30 and V31 fixtures using Flyway. Each
upgrade to V32 checks startup, login, password change, wiki access, previous
checksums, foreign key delete rules and synthetic wiki, image and map data.
It restores each pre-upgrade dump into another schema and repeats the upgrade.
No live database or backup is required for these checks. A synthetic fixture
cannot establish production readiness.

## V32 review

V32 keeps both signed INT types and allows NULL for anonymous authors. The
wiki user reference keeps RESTRICT and the map user reference keeps CASCADE.
No backfill or permission change is required. Each ALTER may acquire metadata
locks, rebuild its table and commit independently. Check actual row counts,
table sizes, available space and active transactions before scheduling.
If the second ALTER fails, preserve the schema, logs and Flyway history for
review. Do not retry blindly or run repair. Reverting to NOT NULL after
guest writes would require resolving those rows. Test recovery from a
verified pre-upgrade backup on an isolated instance first.

## Release evidence

Apply the full [mandatory production gate](../../AGENTS.md) before any migration, startup advice or recovery. Record evidence without secrets or production data.

1. Identify deployed and target Flyway versions, migration checksums, actual server engine, version, SQL mode, timestamp defaults, charset and collation.
2. Document the second review, including existing rows, constraints, locks, table sizes and implicit commits.
3. Record separate results for complete clean and deployed-schema upgrade runs on matching disposable databases. Include schema validation, startup, data preservation, login, feature behavior and recovery checks.
4. Before each production migration explicitly remind the user to create a fresh manual backup and wait for confirmation of creation and restorability. This document cannot substitute for that exchange.
5. Report **NOT SAFE TO DEPLOY** for any missing or failed prerequisite. Never repair automatically. Apply the separate recovery requirements in the root rules.
