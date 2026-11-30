# Testing StockFlow

## Unit tests (no database or running server)

From the repository root in PowerShell:

    .\mvnw.cmd test

The 16 unit tests cover product stock thresholds, order snapshots, reservations, cancellations, idempotency, purchase receipt, status transitions, stale edits, deletion restrictions and authentication throttling. The eight database integration tests are skipped unless explicitly enabled.

## PostgreSQL integration tests (opt-in)

In pgAdmin, connect as a role permitted to create databases. Open Query Tool on the postgres maintenance database and execute:

    CREATE DATABASE stockflow_test OWNER stockflow_user;

Do not run this again if the database already exists. This dedicated database is disposable test data, not your working StockFlow database. Tests use the hardcoded localhost:5432/stockflow_test JDBC URL, the stockflow_user role, explicit test-only application credentials and a separate random HTTP port. Flyway applies the real migrations. The tests do not clean or truncate any database, and uniquely named fictional test records remain after each run.

In a PowerShell terminal at the repository root:

    $env:STOCKFLOW_TEST_DB_PASSWORD = [System.Net.NetworkCredential]::new("", (Read-Host "Database password" -AsSecureString)).Password
    $env:STOCKFLOW_RUN_INTEGRATION_TESTS = "true"
    .\mvnw.cmd test
    Remove-Item Env:STOCKFLOW_RUN_INTEGRATION_TESTS,Env:STOCKFLOW_TEST_DB_PASSWORD -ErrorAction SilentlyContinue

Use the PostgreSQL password of stockflow_user, not the web application administrator password. The frontend and ordinary backend need not be stopped. Run one suite at a time; the aggregate-report test assumes no other writers to the test database. Integration tests check real Flyway migration startup, rollback, concurrent stock reservations, concurrent idempotent retry, cancellation, stale versions, HTTP access control and report aggregation.

## Existing HTTP smoke suite (development database)

    powershell -ExecutionPolicy Bypass -File .\scripts\test-security.ps1

This requires the running backend on port 8080 and your web administrator password. Unlike the JUnit integration suite, this intentionally creates fictional records in the normal development database.

## Results

Maven Surefire writes test results to target/surefire-reports. A successful build alone does not mean the integration tests ran: inspect the skipped count. Do not claim all tests passed until they execute. Browser UI testing remains manual for now.

The eighth integration test verifies the generated OpenAPI JSON, bearer scheme, public versus protected routes, upload media type and Swagger UI availability. The integration context explicitly enables documentation; ordinary deployments disable it by default.
