# ADR-004: Transaction Text Search and Formula-Safe CSV Export

- **Status:** Accepted
- **Date:** 2026-12-16

## Context and Problem

Users need to search transactions by free-text query across merchant names and descriptions, and export filtered transaction history as a CSV file without exposing spreadsheet applications to CSV formula injection.

## Decision

1. **Text Search (`q` parameter):**
   - Extend `FinancialTransactionFilterRequest` with an optional `String q` (max 100 chars).
   - Extend `FinancialTransactionSpecifications` to match `LOWER(merchant) LIKE '%...%' OR LOWER(COALESCE(description, '')) LIKE '%...%'` (escaping SQL `LIKE` wildcards `%`, `_`, `\`) scoped to the authenticated user and `deleted_at IS NULL`.
   - Add a trigram/expression index migration (`V37__Add_transaction_text_search_index.sql`) or B-tree/pg_trgm index for fast case-insensitive search. (Using standard `LOWER(merchant)` / `LOWER(description)` or `pg_trgm` GIN index if extension is enabled; using `CREATE INDEX IF NOT EXISTS` or `pg_trgm` safely).
2. **Formula-Safe CSV Export (`GET /api/v1/transactions/export`):**
   - Accepts the same `FinancialTransactionFilterRequest` filters (`accountId`, `categoryId`, `transactionType`, `processingStatus`, `fromDate`, `toDate`, `q`).
   - Streams up to a bounded limit (e.g. 10,000 rows) in deterministic newest-first order as `text/csv; charset=UTF-8` with `Content-Disposition: attachment; filename="transactions.csv"`.
   - Neutralizes spreadsheet formulas on every text cell (`accountName`, `categoryName`, `merchant`, `description`) by prefixing a leading single quote `'` whenever the trimmed/raw value starts with `=`, `+`, `-`, `@`, `\t`, or `\r` (reusing the same formula-neutralization rule as `TransactionImportRejectedCsvBuilder`).
3. **Proposed File Paths:**
   - Migration: `services/api-service/src/main/resources/db/migration/V37__Add_transaction_search_index.sql`
   - API: `services/api-service/src/main/java/com/fintrack/apiservice/transaction/{dto/FinancialTransactionFilterRequest.java,repository/FinancialTransactionSpecifications.java,service/FinancialTransactionCsvExportService.java,service/FinancialTransactionService.java,controller/FinancialTransactionController.java}`
   - Frontend: `frontend/src/types/transaction.ts`, `frontend/src/services/transactionApi.ts`, `frontend/src/pages/TransactionsPage.tsx` (search input + Export CSV button)
   - Tests: `FinancialTransactionSpecificationsTest.java`, `FinancialTransactionCsvExportServiceTest.java`, `FinancialTransactionControllerTest.java`

## Alternatives Considered

- **Client-side CSV generation from the current page:** Rejected because users expect filtered exports across all matching pages, not just 15 rows.
- **Full-text `tsvector` column:** Overkill for short merchant/description substrings like `"amzn"` or `"coffee"` where `ILIKE '%...%'` matches partial words naturally.

## Related Documentation

- [Roadmap](../../roadmap.md#after-the-plaid-foundation--convenience-and-product-depth)
- [ADR-001](0001-shared-database-and-domain-extraction.md)
