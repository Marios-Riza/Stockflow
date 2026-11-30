# StockFlow API

## Explore the API locally

In the existing backend PowerShell terminal, stop the server with Ctrl+C, retain the database and JWT environment variables, and run:

    $env:STOCKFLOW_DOCS_ENABLED = "true"
    .\mvnw.cmd spring-boot:run

Open http://localhost:8080/swagger-ui/index.html. The machine-readable description is http://localhost:8080/v3/api-docs (JSON) or http://localhost:8080/v3/api-docs.yaml (YAML).

The documentation is disabled by default; enabling it exposes documentation pages without authentication, not the protected API operations. Disable it for public deployments unless intentionally exposing the API contract. Swagger calls the real backend and can modify the real database.

## Authentication

1. Expand Authentication > POST /api/auth/login.
2. Select Try it out, enter your own local account email and password, and Execute.
3. Copy only the accessToken string from the 200 response.
4. Select Authorize and paste the JWT without the Bearer prefix.
5. Test GET /api/auth/me or a permitted staff endpoint. Tokens expire after 30 minutes. Use Logout in Swagger's authorization dialog to clear the UI token; POST /api/auth/logout revokes the server session.

Never commit credentials or tokens, and never share login response screenshots containing a token.

## Endpoint groups and permissions

| Group | Public | Staff | Customer |
|---|---|---|---|
| Authentication | Register, login | Own account, logout, change password | Own account/profile, logout, change password |
| Products / images | Active catalog, active product detail/image | Create, edit, archive, remove unused products, upload/remove images | Public reads |
| Categories | Read | Manage | Public reads |
| Customers / suppliers | None | Manage | None |
| Sales orders | None | Create, list, status, cancel | Own orders only; create/cancel eligible orders |
| Purchase orders | None | Manage | None |
| Stock movements / reports | None | Read | None |
| Employees | None | ADMIN only | None |

Staff means ADMIN or MANAGER unless otherwise specified. The OpenAPI bearer scheme describes authentication; service/controller checks enforce ownership and role restrictions.

## Important contracts

- Product PUT requires the current version from the product response; 428 if missing and 409 if stale.
- Sales order POST accepts an optional UUID Idempotency-Key header. A retry of matching items under the same customer/actor/key returns the original order (201); changed items return 409. Customer checkout always uses a key.
- Product image upload is multipart/form-data with field file; JPEG/PNG only; max 2 MB input and 4 megapixels. Success is 204.
- Reports use inclusive UTC date ranges (maximum 366 days), delivered sales and received purchase values. Inventory is current retail value, not profit.
- Pagination uses zero-based page and bounded size.
- Typical errors: 400 invalid input, 401 missing/expired authentication, 403 forbidden, 404 missing resource, 409 conflict, 413 upload too large, 428 missing edit version, 429 throttled authentication. The generated document identifies success and authentication responses; not every conditional business error is enumerated per operation.
