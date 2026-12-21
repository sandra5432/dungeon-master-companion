# Pardur project instructions

## Explicit consent required for computer control

Never take control of the user's computer without their prior, explicit
consent for the specific task. This includes background UI automation,
mouse or keyboard input, switching windows or tabs, and interacting with
the user's browser or desktop apps. A request to investigate or test
something alone does not grant consent. Ask first and wait for an explicit
yes. Stay within the approved scope, stop immediately if interrupted or
consent is withdrawn, and obtain fresh consent for any later task.

## Core purpose of the Pardur MCP

The user develops ideas, writes text and creates images in ChatGPT, then asks
ChatGPT to save them directly to the Pardur wiki. Prioritize this workflow in
all MCP design, implementation, troubleshooting and acceptance tests.
Never suggest or implement downloading, saving locally, selecting a local
file or uploading it again as a workaround for content already in ChatGPT.
Local upload is allowed only as an independent, optional feature for files
the user chooses to provide from their device. Never propose or implement it
as a fallback when direct transfer fails. A successful local upload cannot
satisfy the acceptance criteria for direct transfer from ChatGPT.
If direct transfer is blocked, explain the limitation and investigate that
path. Verify success by checking the requested content in the target wiki
article. Opening a widget alone does not establish success.

## Database selection for local tests

H2 is optional for quick, targeted tests during development. For full test
runs, use only isolated local MariaDB for all database-backed tests. Verify
the effective datasource and disable automatic fallback to H2. If MariaDB
is unavailable, report the full run as blocked. Migration and release
checks always require MariaDB matching production as specified below.

## Production database migrations — mandatory release gate (critical)

Pardur's production data and availability are non-negotiable. Treat every
Flyway migration, schema change, data backfill and recovery operation as
production-critical. A successful H2 test is NEVER sufficient for MariaDB
migration approval. Do not assume the server's database implementation,
version, SQL mode, timestamp defaults, charset/collation or DDL behavior.

Before declaring a migration ready or instructing the user to copy, deploy or
start a build that will apply it:
- Establish the actual production database engine/version and relevant
  configuration (including SQL mode and timestamp defaults); ask the user
  rather than guessing if these are unavailable.
- Review the migration a second time for engine-specific syntax, constraints,
  nullable/default values, existing rows, locks, table size, data loss,
  transaction/implicit-commit behavior, Flyway ordering and checksums.
- Execute the complete migration sequence on a disposable database matching
  production, both from a clean baseline and from the existing deployed
  schema with representative data (preferably a sanitized backup copy).
  Verify schema validation, application startup, data preservation, login,
  and relevant functional/rollback/recovery tests. All migration-gate tests
  must pass; never treat H2 compatibility mode as proof of MariaDB compatibility.
- **MANDATORY MANUAL BACKUP WARNING:** Before every production migration,
  including a normal application start that will automatically execute Flyway
  scripts, explicitly remind the user to create a fresh manual database backup.
  Wait for explicit confirmation that the backup has been created and is
  restorable before advising or proceeding with the migration. An automated
  backup, an old backup, or a generic reminder in documentation does not replace
  the mandatory manual backup reminder and confirmation. Never test destructive
  actions against production.
- If ANY prerequisite or matching-engine test is missing, blocked or fails,
  explicitly mark the migration NOT SAFE TO DEPLOY. Stop the deployment gate;
  do not recommend a production restart or imply readiness. No exceptions for
  convenience, time pressure, or otherwise passing backend/E2E tests.
- Never automatically run generic Flyway repair, alter successful migration
  history, drop tables, or remove production data. A failed migration requires
  a separately reviewed, narrowly scoped recovery plan, user authorization,
  a backup, and matching-engine validation before it can be attempted.

Incident lesson (2026-12-16): V31 passed H2 tests but failed on production
MariaDB with error 1067 (invalid TIMESTAMP default), preventing the app from
starting. This must never be repeated. Do not promise absolute safety; require
verified evidence and a passed release gate instead of assumptions.

### Database Migrations

Production observed on 2026-12-17: MariaDB 10.5.8, utf8 / utf8_general_ci, explicit_defaults_for_timestamp=OFF. Recheck global and application session modes against the [production record](docs/development/database-safety.md) for each release. MySQL Connector/J is a client, not evidence of the server product. Never substitute H2 or a different engine.
- Use **Flyway** for schema management instead of `ddl-auto: create`
- Migration files: `src/main/resources/db/migration/V1__baseline_schema.sql`, `V2__evolve_items.sql`
- Never edit existing migration files — always add new ones
- **Every new migration script requires a second review pass before it is considered complete** — check syntax, verify it applies cleanly on a fresh database, and confirm it does not break existing data

## Working in Pardur

- Select skills using the [Pardur skill guide](docs/development/skills.md). For DB migrations, backfills and recovery use [pardur-migration](.agents/skills/pardur-migration/SKILL.md). For release preparation use [pardur-release](.agents/skills/pardur-release/SKILL.md). For interactive local browser checks use [playwright-cli](.agents/skills/playwright-cli/SKILL.md) with the local command in the guide. If discovery is unavailable, read the linked instructions directly. Project gates apply independently of skill availability.

- Before editing, inspect git status, relevant diffs, existing implementations and tests. Preserve unrelated work, including untracked files. Never reset --hard, clean the worktree or overwrite others' edits. Never delete production files or backups without explicit authorization.
- For substantial changes, outline a short plan. Work independently through implementation and verification. Ask only for missing decisions, required approvals or information. Follow existing conventions and avoid unrelated refactors.
- Never commit or push without explicit authorization. The manual gate below applies to every push.
- Read [architecture](docs/development/architecture.md) for project structure. For any application change or review, read [backend/AGENTS.md](backend/AGENTS.md), including its frontend rules. For browser tests also read [e2e/AGENTS.md](e2e/AGENTS.md). Apply all relevant rules even when starting from the repository root.
- Before database work, also read [database safety](docs/development/database-safety.md). The production gate above always applies, including during recovery and release advice.
- Keep project instructions outside application resources. Never copy local tool permission lists or secrets into versioned files.

## Default Windows deployment package

For every Pardur deployment preparation, use the pardur-release skill and run
`powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File scripts/prepare-server.ps1` from the project root.
Prepare the private folder `target/pardur-server` with the current working tree,
including the real start-pardur.bat, server.env.local, backend/.env, backend/pom.xml,
backend/src/main, Caddyfile and start-pardur-https.bat. Keep the existing server
layout. Java 21, Maven and MariaDB are installed and Caddy is already running.
The BAT builds the JAR on the server. Exclude Caddy installation, templates,
tests, build outputs, dependencies, backups and local development data.
Preserve private settings, never print, commit or publish them. Verify the
package and build from a separate source copy. Report size and gate status.
Preparation alone never authorizes transfer, restart or migration.

## Verification and documentation

- Reproduce bugs before fixing when feasible and add regression coverage. Run affected tests using [testing instructions](docs/development/testing.md). Verify UI changes in a browser on desktop and mobile layouts and inspect console errors.
- For behavior changes, check and update affected docs under docs/ alongside the code. Use features-allgemein.md for shared behavior, features-A-marktplatz.md for marketplace, features-B-welt.md for worlds, timeline and wiki, features-C-admin.md for administration, features-D-idea-board.md for ideas and features-E-mcp.md for MCP.
- After substantial changes report what changed, affected files, checks and results, database impact and open issues. Always disclose skipped or failed checks. Give an explicit migration gate status for database changes.

## Security Checklist
- [ ] No credentials in source code — use env vars
- [ ] All admin endpoints protected by `hasRole("ADMIN")`
- [ ] Input validated on all request bodies (`@Valid`)
- [ ] SQL injection impossible — use JPA/parameterized queries only
- [ ] Passwords stored as BCrypt hashes
- [ ] Session cookie: `httpOnly=true`, `secure=true` in production
- [ ] HTTPS enforced in production

Use only an isolated local dev database and dev accounts for the smoke test. Resolve Maven as described in the testing instructions.

## Before Every `git push` — Manual Test Gate

**REQUIRED:** Before running `git push`, always ask the user:

> "Before I push, please do a quick manual smoke test:
> 1. Start the app (`Set-Location backend; & $maven spring-boot:run "-Dspring-boot.run.profiles=dev"`)
> 2. Log in as `admin` / `4711` — confirm the password-change overlay appears
> 3. Change the password, confirm the app loads normally after
> 4. Create a timeline event, verify it appears attributed to your user
> 5. Log out, log in as `user` / `user`, create an event, confirm edit/delete only appears on your own events
> 6. Log back in as admin — confirm the ⚙ gear icon is visible and user management works
>
> All good to push?"

Do **not** push until the user confirms.
