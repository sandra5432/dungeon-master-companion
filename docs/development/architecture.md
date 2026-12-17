# Pardur architecture

Pardur manages tabletop campaigns, marketplace items, worlds, timelines, wiki content, ideas, users and permissions. Integrations include Discord and MCP with OAuth. Build new features in the Spring Boot application and its vanilla frontend. Any archived Node.js/Express prototype is reference only. Never modify, extend or base new features on it.

```
pardur-app/
├── backend/          # Spring Boot (Maven)
│   └── src/main/java/com/pardur/
│       ├── controller/   # REST controllers (@RestController)
│       ├── service/      # Business logic (@Service)
│       ├── repository/   # Data access (@Repository, JpaRepository)
│       ├── model/        # JPA entities (@Entity)
│       ├── dto/          # Request/Response DTOs
│       ├── security/     # Spring Security config
│       └── exception/    # Global exception handling
├── backend/src/main/resources/static/  # Vanilla HTML, CSS and JavaScript
├── backend/src/main/resources/db/migration/  # Flyway SQL
└── e2e/              # Playwright
```

Java 21, Spring Boot 3, Maven and MariaDB (MySQL Connector/J) are the application stack. Node.js runs project tooling and tests. See [application rules](../../backend/AGENTS.md).
