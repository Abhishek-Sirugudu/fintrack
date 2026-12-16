# Changelog

## Unreleased

### Security & Authentication
- Shortened JWT access tokens to 15 minutes and added `token_version` + Redis-backed session-state checks for prompt revocation, role changes, and deactivation.
- Added refresh-token family tracking (`family_id`) so reusing a rotated refresh token revokes the entire family.
- Added `POST /api/v1/auth/logout-all`, password change, single-use hashed forgot/reset password tokens, email verification (Mailpit in Compose, Amazon SES in AWS), per-account login throttling, optional TOTP 2FA, and non-fail-open in-memory fallback rate limiting.
- Replaced hard user delete with deactivation, added `POST /api/v1/users/{id}/erase` PII anonymization, and added one-time admin bootstrap from environment variables.

### Features & Reliability
- Added version-checked transaction editing and soft delete (`deleted_at`) with audit history, `Idempotency-Key` enforcement, and user retry for failed transactions.
- Added SHA-256 duplicate import detection, lookalike review flagging, paginated import history, import retry, and import undo.
- Added SQS dead-letter queue handling and admin redrive, budget-change alert re-triggering, notification mark-all-read, whole-word/Housing/per-user categorization rules, and account reopening.
- Updated Dashboard to separate Assets, Liabilities (`CREDIT_CARD`), and Net Worth with negative-balance flagging, added `AdminUsersPage`, replaced `window.confirm` with accessible confirmation dialogs, persisted tracked `importId` in the URL, and removed the 100-account picker cap.

### Operations, Testing & Infrastructure
- Added Micrometer CloudWatch2 metrics export to both services with CloudWatch alarms for failed outbox events and failed imports.
- Added bounded scheduled retention cleanup jobs (`ApiRetentionCleanupService`, `WorkerRetentionCleanupService`) and 90-day S3 import expiry marking.
- Added ALB HTTPS listener + ACM certificate variables, CloudFront `https-only` origin policy, cheap-default HA/autoscaling Terraform variables, `scripts/bootstrap-terraform.sh`, `docs/RESTORE_DRILL.md`, ArchUnit boundary tests, Vitest + Testing Library unit tests, Playwright E2E tests, and Terraform/Frontend CI workflows.
