# FinTrack API Reference

Interactive OpenAPI documentation is available locally at `http://localhost:8080/swagger-ui/index.html` (disabled in deployed environments by default).

## Authentication & Account Protection (`/api/v1/auth`)
- `POST /api/v1/auth/register` — Register a user and send verification email.
- `POST /api/v1/auth/login` — Authenticate with username, password, and optional `totpCode` (subject to per-account throttling and email verification).
- `POST /api/v1/auth/refresh` — Rotate refresh token (reuse revokes the entire token family).
- `POST /api/v1/auth/logout` — Revoke the supplied refresh token.
- `POST /api/v1/auth/logout-all` — Increment `token_version`, revoke all refresh tokens, and evict session cache.
- `POST /api/v1/auth/change-password` — Change password and revoke all existing sessions.
- `POST /api/v1/auth/forgot-password` / `POST /api/v1/auth/reset-password` — Single-use, hashed, 30-minute password reset flow.
- `POST /api/v1/auth/verify-email` / `POST /api/v1/auth/resend-verification` — Email verification flow.
- `POST /api/v1/auth/totp/setup`, `POST /api/v1/auth/totp/enable`, `POST /api/v1/auth/totp/disable` — Optional RFC 6238 TOTP 2FA.

## Accounts (`/api/v1/accounts`)
- `GET /api/v1/accounts?page=0&size=20&q=...` — Paginated account list with optional name search.
- `POST /api/v1/accounts`, `GET /api/v1/accounts/{id}`, `PUT /api/v1/accounts/{id}` — Account CRUD with optimistic `@Version` locking.
- `PATCH /api/v1/accounts/{id}/close` / `PATCH /api/v1/accounts/{id}/reopen` — Close or reopen an account.

## Transactions (`/api/v1/transactions`)
- `POST /api/v1/transactions` — Requires `Idempotency-Key` header; returns `409 Conflict` if the same key is reused with a different payload.
- `PUT /api/v1/transactions/{id}` / `DELETE /api/v1/transactions/{id}` — Version-checked edit and soft delete with balance reversal, audit log, and outbox budget re-evaluation.
- `POST /api/v1/transactions/{id}/retry` — Retry a `FAILED` transaction.

## Categories & Rules
- `GET/POST /api/v1/categories`, `DELETE /api/v1/categories/{id}` — System and per-user categories.
- `GET/POST /api/v1/categorization-rules`, `DELETE /api/v1/categorization-rules/{id}` — Per-user merchant rules (evicts worker Redis cache on change).

## Imports (`/api/v1/imports`)
- `POST /api/v1/imports` — Multipart CSV upload (`confirmDuplicate=true` required to override SHA-256 duplicate block).
- `GET /api/v1/imports` — Paginated import history; `GET /api/v1/imports/{id}` — Single import status.
- `POST /api/v1/imports/{id}/retry` / `POST /api/v1/imports/{id}/undo` — Retry failed import or undo committed rows/balances/budgets.

## Budgets, Summaries & Notifications
- `GET/POST/PUT /api/v1/budgets`, `GET /api/v1/budgets/usage`
- `GET /api/v1/summaries/cash-flow`, `category-spending`, `account-spending`
- `GET /api/v1/notifications`, `PATCH /api/v1/notifications/{id}/read`, `PATCH /api/v1/notifications/read-all`

## Administration (`ROLE_ADMIN`)
- `GET /api/v1/users`, `PUT /api/v1/users/{id}`, `DELETE /api/v1/users/{id}` (deactivates), `POST /api/v1/users/{id}/erase` (PII erasure)
- `GET /api/v1/admin/outbox/failed`, `POST /api/v1/admin/outbox/{id}/requeue`, `POST /api/v1/admin/outbox/requeue-failed`
- `POST /api/v1/admin/dlq/redrive`
