# Development plan

Rule: finish and test one phase before continuing. A blocked gate is not a pass. This roadmap covers the entire request; later phases are not silently marked implemented by scaffolding.

| Phase | Scope / tasks | Dependencies | Acceptance gate | Status |
|---|---|---|---|---|
| 1 | Inspect repo and sources; requirements baseline; architecture/ERD; technology selection; traceability; Git conventions; runnable backend/frontend shells; Compose design | User brief and reference PDF | Maven verify, frontend typecheck/build/tests, API smoke, documentation completeness | PASSED |
| 2 | Flyway master-data migrations; JPA entities/repositories; local OIDC JWT validation; user/role/entity grants; organization/entity/branch/customer APIs; audit; input/error handling; OpenAPI; local IdP configuration | Phase 1 gate; PostgreSQL; local IdP | Real PostgreSQL migration/constraint tests; JWT signature/issuer/audience/expiry tests; RBAC and cross-entity negative tests; CRUD/audit rollback; Compose smoke | PASSED |
| 3 | Canonical invoice DTOs; decimal calculations; tax categories; note references; immutable invoice snapshots; idempotency/concurrent duplicates; atomic outbox; leasing/retry/dead-letter; intake API | Phase 2 pass; synthetic ERP examples; tax scenarios | Monetary vectors; invalid inputs; DB rollback; concurrent duplicates; crash recovery; API contract | LOCAL INTAKE AND WORKER TESTED · ERP adapter pending |
| 4 | Acquire official SDK/manual/security standards; map UBL and business rules; invoice UUID/ICV/PIH lifecycle; signing/QR fixtures; local SDK adapter; validation reports | Phase 3 pass; official SDK and spec versions | Synthetic standard/simplified invoice and note fixtures pass local SDK; invalid fixtures fail; report/version storage tested | PASSED (local synthetic gate) |
| 5 | CSR/CSID lifecycle and secure keys; sandbox clearance/reporting; verified status history; reconciliation; archive/downloads; certificate monitoring | Phase 4 pass; authorized sandbox and credentials | Sandbox onboarding/submission evidence; expiry/renewal; ambiguous timeout reconciliation; scoped archive access | IN PROGRESS (sandbox blocked) |
| 6 | Enterprise dashboard; create/search/page/filter invoices; rejection details; XML/PDF retrieval; notes; entity/branch/users; integration/certificate/audit/settings views; Arabic/English RTL and themes; analytics/notifications | Phase 5 pass and stable APIs | Browser E2E; mobile/desktop/RTL; accessibility; authorization; genuine vs simulated status distinction | LOCAL GATE PASSED (sandbox dependency open) |
| 7 | UAE mock ASP port; outbound/inbound/credit notes; PINT AE mapping; webhook verification and replay defense; provider switching; separate delivery/reporting states | Phase 6 pass; current UAE technical specs | Adapter contracts; duplicate/reordered webhooks; simulated status labels; real sandbox only when supplied | NOT STARTED |
| 8 | Security/performance/integration tests; dependency scanning; rate limiting; recovery/fault injection; Postman suite; operational telemetry | Phases 1–7 pass | Agreed load/security criteria; no tenant leakage; backup restore; failure recovery | NOT STARTED |
| 9 | Docker deployment hardening; TLS/secrets/backup runbooks; environment separation; migration/rollback policy; controlled pilot and support plan | Phase 8 pass; hosting and approvals | Deployment/restore rehearsal; pilot UAT; formal business/security/regulatory/operations approval | NOT STARTED |

## Current blockers and decisions

- Formal SRS absent: working baseline is the pasted request; the PDF is an email reference. SRS reconciliation remains open.
- User chose a local identity provider for now; no corporate integration required at this stage.
- Local Colima and PostgreSQL are available for integration tests.
- Supplied SDK 3.0.8 passes the local synthetic gate. Current SDK provenance and standards coverage remain unverified. Sandbox credentials and submission authorization remain absent.
- No production connection is permitted by current authorization.

## Verification log

Phase 1: local gate PASSED (4 backend tests, 2 frontend tests, typecheck/build and live browser smoke). See docs/verification/PHASE1.md.
Phase 2: PASSED on 2026-12-23 with real PostgreSQL/Testcontainers, 13 CoreIT tests, JWT checks, local Keycloak realm, and browser login/refresh/logout. See docs/verification/PHASE2.md.
Phase 3: PASSED on 2026-12-23 with InvoiceIT coverage for server decimal calculation, idempotency, duplicate protection, entity scope and transactional job creation. The ERP/POS intake contract is now implemented as a versioned boundary; direct ERP/POS connectors remain deployment-specific.

Phase 4: local synthetic gate PASSED on 2026-12-23 with SDK 3.0.8 and Java 11. Six signed fixtures passed local checks and the invalid fixture failed. SDK provenance and current standards coverage remain unverified. See docs/verification/PHASE4.md for limitations.



Phase 5: local simulation implemented. Real sandbox onboarding and submissions await authorized test credentials and current API contracts. See docs/verification/PHASE5.md.

Phase 6: local dashboard gate passed with PostgreSQL, frontend tests, production build and live browser checks. See docs/verification/PHASE6.md. Phase 5 sandbox acceptance remains open.

## Phase 1–6 stabilization — 2026-12-23

The local intake and worker gate now checks database precision, concurrent replay, immutable party snapshots, adjustment linkage, stale jobs and bounded retries. The local SDK gate exercises two consecutive saved synthetic invoices in a disposable database. Regulatory status stays NOT_VALIDATED. See [stabilization evidence](docs/verification/STABILIZATION.md) for limitations.

Phase 5 remains open. The simulation-only HTTP transport has offline tests and no application registration. Real onboarding, contract mapping, CSID exchange and verified sandbox responses require authorized access. Phase 6 is a development dashboard. UAE integration and pilot hardening remain later phases.
