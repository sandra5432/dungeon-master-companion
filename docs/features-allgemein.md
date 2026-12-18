# Features — Allgemein

| Feature ID | Feature Name | Description                                                                                                                                                                                  | Access |
|------------|--------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|--------|
| AL-G-001 | Einloggen | Nutzer können sich mit Benutzername und Passwort einloggen. Nach erfolgreichem Login werden rollenabhängige UI-Elemente (Admin-Funktionen, Welt-Aktionen) eingeblendet.                      | Alle |
| AL-G-002 | Ausloggen | Ein eingeloggter Nutzer kann sich über einen Button abmelden. Die Session wird serverseitig beendet und die Ansicht wechselt in den nicht-eingeloggten Zustand auf den Marktplatz.           | Eingeloggte Nutzer |
| AL-G-003 | Dark / Light Mode umschalten | Ein Button in der Navigationsleiste wechselt zwischen Dark Mode (🌙) und Light Mode (☀️). Die Auswahl wird im Browser (localStorage) gespeichert und beim nächsten Besuch wiederhergestellt. | Alle |
| AL-G-004 | HTTPS-Zugriff | Caddy sichert die Webseite über HTTPS und erneuert Zertifikate automatisch. | Alle |
| AL-G-005 | MCP per OAuth verbinden | Freigeschaltete Nutzer verbinden ihr Pardur-Konto mit ChatGPT; normale Anmeldung bleibt getrennt. | Freigeschaltete Nutzer |
| AL-G-006 | Eingeloggt bleiben | Option für eine dauerhafte Anmeldung im Login-Dialog. | Nutzer |

Details: [Features - MCP](features-E-mcp.md).
