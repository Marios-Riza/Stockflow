# StockFlow with Docker

## Local setup (Windows PowerShell)

Install Docker Desktop with WSL 2. Open the repository root and run:

    powershell -ExecutionPolicy Bypass -File .\scripts\init-docker.ps1
    docker compose up -d --build --wait --wait-timeout 180
    docker compose ps

The initialization script creates an ignored .env file with random credentials. It does not overwrite existing credentials. Open .env privately in VS Code to retrieve STOCKFLOW_DOCKER_ADMIN_PASSWORD. The Docker administrator email defaults to admin@stockflow.local; it is a separate account from your native development database.

Open http://localhost:8088 for the frontend and http://localhost:18080/swagger-ui/index.html for optional Swagger. The backend port is loopback-only, and PostgreSQL has no published host port. Native development ports 5173, 8080 and 5432 remain available. No existing database records are imported.

## How it works

The backend Dockerfile builds the Maven JAR in a Java 21 JDK stage and copies it into a smaller JRE stage that runs as a non-root user. The frontend Dockerfile builds TypeScript and React using Node.js, then serves the compiled static files through Nginx. Nginx forwards /api requests to backend:8080 over the Compose network. The browser only needs the frontend URL.

Compose starts the database first and waits for health checks. Spring Boot applies Flyway migrations on startup. PostgreSQL 18 uses a named volume mounted at /var/lib/postgresql. Data persists when containers are recreated.

## Useful commands

    docker compose ps
    docker compose logs -f backend
    docker compose stop
    docker compose start
    docker compose down
    docker compose up -d --build

Ordinary down preserves the named volume. Do not use down -v on a database you want to keep. It deletes the Compose database volume. Do not delete .env or regenerate credentials for an existing volume without planning credential rotation. The initial administrator password applies only when no administrator exists.

## Continuous integration

The GitHub Actions workflow runs 24 Java tests (including PostgreSQL integration tests), verifies that no tests were skipped, compiles the React application, builds both Docker images and smoke-tests the complete Compose stack. CI uses disposable databases and credentials and removes its own volume at the end. There is no automatic production deployment yet.

The frontend Docker build and CI use npm ci with the committed package-lock.json. Dependency changes must update both package.json and package-lock.json; verify with npm ci and npm run build before committing.

## Scope and production considerations

This Compose setup is for local demonstration, not a fully hardened public deployment. The database container uses the initial PostgreSQL bootstrap role; production should use a separate least-privilege application role and managed secrets. The reverse proxy currently shares a backend rate-limit IP bucket across clients; production requires trusted proxy handling or gateway limits. Use HTTPS for a public deployment, disable Swagger unless intentionally exposed, and configure backups. The local .env contains secrets in plaintext and should never be committed or shared.
