# ADR-002: Recurring Monthly Budget Templates

- **Status:** Accepted
- **Date:** 2026-12-16

## Context and Problem

FinTrack currently stores budgets per `(user_id, category_id, budget_month)` in `budget`. Users must manually recreate recurring category budgets each month. We want recurring monthly budget templates that:
1. Materialize concrete `budget` rows for active months without ever creating duplicate `(user_id, category_id, budget_month)` entries.
2. Preserve manually created or edited monthly budgets (manual overrides win for that month).
3. Support effective start/end months, pausing/deletion without deleting historical materialized budgets, and on-demand + scheduled materialization.

## Decision

1. **Data Model (`V35__Create_recurring_budget_template_table.sql`):**
   - Add `recurring_budget_template` (`id`, `user_id`, `category_id`, `amount`, `warning_threshold_percentage`, `start_month`, `end_month`, `active`, `version`, `created_at`, `updated_at`) with a partial unique index `uq_recurring_budget_user_category_active` on `(user_id, category_id) WHERE active = TRUE`.
   - Add nullable `template_id BIGINT REFERENCES recurring_budget_template(id) ON DELETE SET NULL` to `budget`.
2. **Duplicate Prevention & Manual Precedence:**
   - Materialization inserts into `budget` using `INSERT ... ON CONFLICT (user_id, category_id, budget_month) DO NOTHING` (backed by existing `uq_budget_user_category_month`).
   - If a user already created a manual budget for `(user_id, category_id, month)`, materialization skips that month and never overwrites it.
   - Materialized budgets trigger `OutboxEventWriter.writeBudgetEvaluationRequested` so current-month spend is evaluated immediately.
3. **Materialization Execution:**
   - Performed in `api-service` (which owns `budget` writes and Flyway) via:
     - Immediate materialization for the current month when a template is created/updated (if within `[start_month, end_month]`),
     - On-demand ensure-materialized when `GET /api/v1/budgets` or `GET /api/v1/budgets/usage` queries a month,
     - A bounded `@Scheduled` monthly materialization job (`RecurringBudgetMaterializationJob`).
   - Deleting or deactivating a template sets `active = FALSE` (or deletes the template with `ON DELETE SET NULL` on `budget.template_id`) so historical monthly `budget` rows remain intact.
4. **Proposed File Paths:**
   - Migration: `services/api-service/src/main/resources/db/migration/V35__Create_recurring_budget_template_table.sql`
   - Entities/Repos: `services/api-service/src/main/java/com/fintrack/apiservice/budget/{entity/RecurringBudgetTemplate.java,repository/RecurringBudgetTemplateRepository.java}` (and `templateId` on `Budget.java`)
   - Service/Controller/DTOs: `services/api-service/src/main/java/com/fintrack/apiservice/budget/{dto/RecurringBudgetTemplateCreateRequest.java,dto/RecurringBudgetTemplateResponse.java,service/RecurringBudgetTemplateService.java,controller/RecurringBudgetTemplateController.java}` (`/api/v1/budget-templates`)
   - Frontend: `frontend/src/types/budget.ts`, `frontend/src/services/budgetApi.ts`, `frontend/src/pages/BudgetsPage.tsx`
   - Tests: `RecurringBudgetTemplateServiceTest.java`, `RecurringBudgetTemplateControllerTest.java`, `frontend/src/pages/__tests__/BudgetsPage.test.tsx`

## Alternatives Considered

- **Virtual/computed budgets without materializing `budget` rows:** Rejected because `worker-service` budget evaluation, `notification.budget_id` / `budget_version`, and `GET /api/v1/budgets/usage` all join against concrete `budget` rows.
- **Materializing inside `worker-service`:** Rejected because `api-service` owns `budget` CRUD and `OutboxEventWriter`, and on-demand `GET` queries need synchronous availability.

## Benefits, Costs, and Limitations

- **Benefits:** Zero duplicate months guaranteed by PostgreSQL unique constraints, manual budgets never overwritten, works seamlessly with existing budget evaluation and alerts.
- **Limitations:** Budget rollover (carrying unused amounts forward) is explicitly deferred to separate work.

## Reconsideration Triggers

- If template count grows large enough that synchronous `GET` materialization adds measurable latency, move to pre-materializing upcoming months solely via a scheduled batch job.

## Related Documentation

- [Roadmap](../../roadmap.md#4-recurring-monthly-budgets)
- [ADR-001](0001-shared-database-and-domain-extraction.md)
