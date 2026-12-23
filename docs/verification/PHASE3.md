# Phase 3 verification — 2026-12-23

Status: PASSED for the requested synthetic invoice checkpoint. Phase 4 has not started. No official SDK validation or tax-authority submission is claimed.

- PostgreSQL/Testcontainers gate: 20 tests, 0 failures, 0 errors, 0 skipped across JWT, foundation, Phase 2 core and Phase 3 invoice suites.
- Phase 3 scenarios: server-calculated decimal totals; local `NOT_VALIDATED` status; atomic invoice/line/tax/job/audit persistence; idempotency replay and changed-payload conflict; duplicate source-number conflict; invalid tax and discount rejection; cross-entity references and authorization; mixed tax-category aggregation; missing idempotency and pagination limits.
- Production frontend build passes in the container image after the invoice workspace was added. The workstation Vitest runner was resource-limited while spawning workers; the real browser check below is the acceptance evidence for the user flow.
- Browser acceptance check: real Keycloak login, synthetic entity setup, branch/customer load, invoice creation, saved total check (`230.00` for 2 × 100.00 at 15%), refresh persistence and logout.
- Container stack: PostgreSQL 17, Keycloak 26.8.4, Spring Boot backend and Nginx frontend run on loopback ports 5432, 8180, 8090 and 5173.

The invoice form demonstrates one standard taxable line and server arithmetic. Credit/debit note fields and the durable worker implementation remain later refinements. The processing job is created transactionally; no remote delivery worker is enabled. Regulatory XML, signing, QR, SDK validation, CSID onboarding, clearance and reporting remain Phase 4+.
