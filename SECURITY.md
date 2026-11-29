# Local security setup

StockFlow uses Spring Security bearer JWTs signed with HS256, BCrypt password hashes,
and database-backed login sessions. Tokens expire after 30 minutes. Logout revokes
the current session; changing a password revokes all sessions for that account.

## Environment
Set STOCKFLOW_DB_PASSWORD as before. Set STOCKFLOW_JWT_SECRET to a base64-encoded
cryptographically random secret containing at least 32 bytes. Keep it outside Git.
The first startup requires STOCKFLOW_ADMIN_EMAIL and STOCKFLOW_ADMIN_PASSWORD
(minimum 12 characters, maximum 72 UTF-8 bytes). Subsequent startups do not reset
the administrator password. Keep the administrator credentials safe.

## API
- POST /api/auth/register: creates only CUSTOMER accounts and a linked customer profile.
- POST /api/auth/login: returns accessToken, tokenType, expiresAt, account.
- GET /api/auth/me: current account and customer profile.
- PUT /api/auth/me/profile: own customer name, phone and address (email immutable).
- POST /api/auth/logout: revoke current bearer token.
- POST /api/auth/change-password: currentPassword and newPassword; login again afterward.
- GET /api/admin/employees: administrator only.
- POST /api/admin/managers: administrator creates a manager using email and password.
- PATCH /api/admin/managers/{id}/active: enable or disable manager account.
- GET/POST /api/orders and GET /api/orders/{id}: customers restricted to their own customer ID.
- POST /api/orders/{id}/cancel: owner or staff may cancel an eligible order.
- PATCH /api/orders/{id}/status: staff only.
- Products and categories GET are public; other business operations require staff.

Use Authorization: Bearer <accessToken> for protected routes. Existing manually
created customer profiles are not automatically claimed during registration; they
remain offline customers until a verified linking workflow is added.

Run scripts/test-security.ps1 against a running local instance using fictional data.
It creates test accounts, product and an order and leaves the records in the database.
Do not run it against production. Deployment requires HTTPS, rate limiting for login
and registration, secure frontend token handling, account recovery and email
verification. No refresh token or password recovery flow is implemented yet.
