# ADR-003: Email Budget Alerts with Preferences, Retries, and Duplicate Prevention

- **Status:** Accepted
- **Date:** 2026-12-16

## Context and Problem

FinTrack currently persists in-app `notification` rows in `worker-service` (`NotificationService.createIfRequired`) when a budget crosses its warning threshold or limit. Users also need email budget alerts with:
1. Per-user notification preferences (enable/disable email alerts, choose whether to email on `BUDGET_WARNING`, `BUDGET_EXCEEDED`, or both).
2. Reliable retries with exponential backoff when the email provider fails, without blocking SQS transaction/budget processing.
3. Strict duplicate prevention (at most one email per `(notification_id)` / `(budget_id, budget_version, type)`).
4. Keeping PostgreSQL `notification` history authoritative.

## Decision

1. **Data Model (`V36__Add_notification_preferences_and_email_delivery.sql`):**
   - Create `notification_preference` (`user_id` PK, `email_alerts_enabled BOOLEAN NOT NULL DEFAULT TRUE`, `email_on_warning BOOLEAN NOT NULL DEFAULT TRUE`, `email_on_exceeded BOOLEAN NOT NULL DEFAULT TRUE`, `updated_at TIMESTAMPTZ`).
   - Create `notification_email_delivery` (`id`, `notification_id` UNIQUE FK -> `notification(id) ON DELETE CASCADE`, `user_id`, `status` (`PENDING`, `SENT`, `FAILED`), `attempt_count`, `next_attempt_at`, `last_error`, `sent_at`, `created_at`, `updated_at`).
2. **Delivery & Retry Architecture (Inside `worker-service`):**
   - When `worker-service` `NotificationService` creates a new `Notification`, it checks `notification_preference` (defaulting to enabled if no row exists yet, or skipping if disabled/unverified email) and inserts a `PENDING` `notification_email_delivery` row (`ON CONFLICT (notification_id) DO NOTHING`).
   - A scheduled `NotificationEmailRelayService` in `worker-service` claims `PENDING` rows (`FOR UPDATE SKIP LOCKED`), sends via `NotificationEmailSender` (supporting `log`, `smtp`/Mailpit, and AWS `ses` — matching `api-service`), marks `SENT`, or schedules exponential backoff (`30s * 2^attempt` capped at `1h`, max 8 attempts -> `FAILED`).
   - Keeping email delivery in `worker-service` avoids introducing a third service while isolating provider latency/outages from SQS message acknowledgment.
3. **Proposed File Paths:**
   - Migration: `services/api-service/src/main/resources/db/migration/V36__Add_notification_preferences_and_email_delivery.sql`
   - API Preferences: `services/api-service/src/main/java/com/fintrack/apiservice/notification/{entity/NotificationPreference.java,repository/NotificationPreferenceRepository.java,dto/NotificationPreferenceResponse.java,dto/NotificationPreferenceUpdateRequest.java,service/NotificationPreferenceService.java,controller/NotificationPreferenceController.java}` (`/api/v1/notifications/preferences`)
   - Worker Delivery: `services/worker-service/src/main/java/com/fintrack/workerservice/notification/{entity/NotificationPreference.java,entity/NotificationEmailDelivery.java,entity/EmailDeliveryStatus.java,repository/NotificationPreferenceRepository.java,repository/NotificationEmailDeliveryRepository.java,mail/NotificationEmailSender.java,service/NotificationEmailRelayService.java}`
   - Frontend: `frontend/src/types/notification.ts`, `frontend/src/services/notificationApi.ts`, `frontend/src/pages/NotificationsPage.tsx` (preferences toggle panel)
   - Tests: `NotificationPreferenceServiceTest.java`, `NotificationEmailRelayServiceTest.java`, `NotificationPreferenceControllerTest.java`

## Alternatives Considered

- **Sending email synchronously inside the SQS listener:** Rejected because transient SMTP/SES failures would delay or DLQ transaction/budget processing.
- **Separate notification microservice:** Deferred until email volume or multi-channel fan-out warrants independent deployment and scaling.

## Benefits, Costs, and Limitations

- **Benefits:** Database-enforced deduplication (`UNIQUE(notification_id)`), non-blocking retries, user-controlled preferences, and zero new infrastructure.
- **Limitations:** Requires `spring-boot-starter-mail` / `sesv2` in `worker-service` `pom.xml`.

## Related Documentation

- [Roadmap](../../roadmap.md#6-notification-delivery)
- [ADR-001](0001-shared-database-and-domain-extraction.md)
