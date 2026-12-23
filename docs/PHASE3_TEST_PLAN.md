# Phase 3 acceptance plan

Scope: a synthetic local invoice workflow for user testing, not regulatory validation. Phase 4 SDK/XML and all authority submissions remain disabled.

## Functional scenarios

1. Signed-in operator selects an authorized entity, branch and customer, enters multiple lines and creates an invoice. The UI uses server-calculated decimal totals and displays the saved invoice.
2. Refresh and sign in again: persisted invoices and totals remain available.
3. Same idempotency key and identical normalized request return the original invoice; changed payload with the same key returns 409. Concurrent requests create one invoice and one processing job.
4. Same document number in the same entity and source is rejected; another entity/source has an independent namespace.
5. Invalid quantities, precision, discount greater than line base, inconsistent tax category/rate and absent note reason/reference are rejected before writes.
6. Cross-entity branch/customer/original-invoice references and unauthorized reads/writes fail. An auditor cannot create invoices.
7. Invoice lines, totals and party snapshot are immutable after local acceptance. Credit/debit notes retain a reference to their source document and a reason.
8. Invoice, lines, taxes, audit record and outbox job commit atomically. Failed intake leaves no partial state.
9. Worker leases survive process interruption; expired leases are reclaimed, stale owners cannot complete jobs, retry limits produce a dead-letter state and successful local processing never claims ZATCA acceptance.
10. List pagination/filtering and detail retrieval preserve entity scope. Regulatory status remains NOT_VALIDATED, submissions remain disabled.

## Decimal policy for this development checkpoint

Use decimal strings in API input and BigDecimal internally. Explicit sample arithmetic: quantity × unit price less line discount, line net rounded to two decimals HALF_UP; tax computed per line on rounded net and rounded HALF_UP to two decimals; document totals sum rounded lines. S requires a positive supplied rate; Z/E/O require zero rate and a reason. This is a documented demonstration arithmetic policy, not a determination of applicable tax treatment. Jurisdictional rates, exemptions, allowances and official rounding compliance still need Phase 4 review and official fixtures.

Concrete vectors: 2 × 100.00 at 15% → 200.00 + 30.00 = 230.00; 3 × 0.335 at 15% → 1.01 + 0.15 = 1.16; 2 × 100.00 less 20.00 at 5% → 180.00 + 9.00 = 189.00. Mixed categories aggregate tax breakdown by category and rate. No client-supplied totals are trusted.
