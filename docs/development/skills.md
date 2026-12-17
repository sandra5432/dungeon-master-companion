# Welche Skills helfen bei Pardur?

Beschreibe dein Ziel in normaler Sprache oder nenne einen Skill mit `$`. Codex soll den kleinsten passenden Satz wählen. Die [Projektregeln](../../AGENTS.md) gelten immer. Die drei folgenden Skills liegen im Projekt. Wenn sie in einer laufenden Sitzung noch nicht angezeigt werden, kann Codex die verlinkte Datei direkt lesen.

| Aufgabe | Skill und Beispiel | Erwartetes Ergebnis |
|---|---|---|
| Browser interaktiv prüfen | [`$playwright-cli`](../../.agents/skills/playwright-cli/SKILL.md) „Prüfe das Wiki lokal auf dem Handy und am Desktop.“ | Reproduzierbare Schritte, sichtbares Ergebnis und Konsolenfehler |
| Schema, Flyway, Datenübernahme oder Recovery prüfen | [`$pardur-migration`](../../.agents/skills/pardur-migration/SKILL.md) „Prüfe die neue Migration gegen den ausgelieferten Stand.“ | Belege für beide Testläufe, fehlende Voraussetzungen und DB-Status |
| Version für Windows vorbereiten | [`$pardur-release`](../../.agents/skills/pardur-release/SKILL.md) „Vergleiche den Kandidaten mit der installierten Version und erstelle einen Freigabebericht.“ | Release Notes, Dateiliste, Tests, Konfiguration und Risiken |

Ein Release mit unbekanntem DB-Stand löst zusätzlich die Migrationsprüfung aus. Auch ohne geänderte SQL-Datei kann beim Serverstart eine ältere Migration ausstehen. Bei fehlenden Nachweisen gilt **NOT SAFE TO DEPLOY**. Ein Skill ist eine Arbeitsanweisung. Er sperrt keinen Server technisch und erteilt keine Berechtigung zum Deployment.

## Vorhandene Werkzeuge kombinieren

Diese Ergänzungen hängen von der jeweiligen Codex-Installation ab. Bei fehlendem Plugin die Projektanleitungen und verfügbaren lokalen Werkzeuge nutzen und Einschränkungen nennen.

| Situation | Auswahl |
|---|---|
| Größeres Feature mit offenen Fragen | Superpowers `brainstorming` für Entscheidungen, `writing-plans` für den Plan und `executing-plans` für einen vorhandenen Plan |
| Fehler reproduzieren und beheben | `systematic-debugging`, bei Bedarf `ij-debugger` für Java oder `chrome-devtools-cli` für Browserdiagnose, dann `test-driven-development` für den Regressionstest |
| Oberfläche entwerfen | `frontend-design` zusammen mit den [Frontend-Regeln](../../backend/AGENTS.md). Vorhandenes Theme und Komponenten erhalten, dann interaktiv prüfen |
| Änderungen begutachten oder Feedback prüfen | `requesting-code-review` bzw. `receiving-code-review`. Delegation nur im erlaubten Umfang |
| Abschluss belegen | `verification-before-completion` mit den [lokalen Tests](testing.md). Für längere Läufe bei Bedarf `command-monitor` |
| Branch abschließen | `finishing-a-development-branch`. Commit, Push und manueller Smoke-Test bleiben an die Projektregeln gebunden |
| Funktionsdokumentation pflegen | Betroffene Feature-Dateien laut AGENTS.md aktualisieren. Dafür genügt die Projektanleitung |

## Playwright unter Windows

Für bestehende automatisierte Tests gelten [E2E-Regeln](../../e2e/AGENTS.md) und [Testanleitung](testing.md). Für die interaktive Prüfung im Projektstamm in PowerShell den Befehl `playwright-cli` der Microsoft-Beispiele durch `node node_modules/playwright/cli.js cli` ersetzen. Voraussetzung sind die installierten Projektabhängigkeiten und für Browserläufe ein verfügbarer Browser.

Nur bei bereits laufender, isolierter lokaler Dev-Instanz mit Testdaten ausführen. Eigene Sitzung verwenden und danach schließen.

```powershell
node node_modules/playwright/cli.js cli -s=pardur-check open http://localhost:8080
node node_modules/playwright/cli.js cli -s=pardur-check snapshot
node node_modules/playwright/cli.js cli -s=pardur-check resize 390 844
node node_modules/playwright/cli.js cli -s=pardur-check console error
node node_modules/playwright/cli.js cli -s=pardur-check close
```

Keine persönlichen Browserprofile, Produktionskonten oder echten Sitzungsdaten verwenden. Screenshots, Traces und gespeicherte Anmeldedaten aus Git heraushalten. Die installierte Playwright-MCP-Anbindung ist bei Bedarf eine Alternative für interaktive Prüfungen.

## Wartung

Der Microsoft-Skill stammt unverändert aus `playwright-core@1.59.1/lib/tools/cli-client/skill` inklusive aller Referenzen. LICENSE und NOTICE stammen aus demselben Paket. Bei Versionswechseln den Paketinhalt mit dem Projekt-Skill vergleichen, Änderungen prüfen und die lokale CLI erneut testen. Pardur-spezifische Hinweise hier pflegen. Die beiden Pardur-Skills bei Änderungen der Startskripte, DB-Regeln oder Release-Abläufe mitprüfen.
