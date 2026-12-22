# Development plan

Rule: finish and test one phase before continuing. A blocked gate is not a pass. This roadmap covers the entire request; later phases are not silently marked implemented by scaffolding.

| Phase | Scope / tasks | Dependencies | Acceptance gate | Status |
|---|---|---|---|---|
| 1 | Inspect repo and sources; requirements baseline; architecture/ERD; technology selection; traceability; Git conventions; runnable backend/frontend shells; Compose design | User brief and reference PDF | Maven verify, frontend typecheck/build/tests, API smoke, documentation completeness | PASSED |
| 2 | Flyway master-data migrations; JPA entities/repositories; local OIDC JWT validation; user/role/entity grants; organization/entity/branch/customer APIs; audit; input/error handling; OpenAPI; local IdP configuration | Phase 1 gate; PostgreSQL; local IdP | Real PostgreSQL migration/constraint tests; JWT signature/issuer/audience/expiry tests; RBAC and cross-entity negative tests; CRUD/audit rollback; Compose smoke | NOT STARTED |
| 3 | Canonical invoice DTOs; decimal calculations; tax categories; note references; immutable invoice snapshots; idempotency/concurrent duplicates; atomic outbox; leasing/retry/dead-letter; intake API | Phase 2 pass; synthetic ERP examples; tax scenarios | Monetary vectors; invalid inputs; DB rollback; concurrent duplicates; crash recovery; API contract | NOT STARTED |
| 4 | Acquire official SDK/manual/security standards; map UBL and business rules; invoice UUID/ICV/PIH lifecycle; signing/QR fixtures; local SDK adapter; validation reports | Phase 3 pass; official SDK and spec versions | Synthetic standard/simplified invoice and note fixtures pass official SDK; deliberately invalid fixtures fail; report/version persisted | NOT STARTED |
| 5 | CSR/CSID lifecycle and secure keys; sandbox clearance/reporting; verified status history; reconciliation; archive/downloads; certificate monitoring | Phase 4 pass; authorized sandbox and credentials | Sandbox onboarding/submission evidence; expiry/renewal; ambiguous timeout reconciliation; scoped archive access | NOT STARTED |
| 6 | Enterprise dashboard; create/search/page/filter invoices; rejection details; XML/PDF retrieval; notes; entity/branch/users; integration/certificate/audit/settings views; Arabic/English RTL and themes; analytics/notifications | Phase 5 pass and stable APIs | Browser E2E; mobile/desktop/RTL; accessibility; authorization; genuine vs simulated status distinction | NOT STARTED |
| 7 | UAE mock ASP port; outbound/inbound/credit notes; PINT AE mapping; webhook verification and replay defense; provider switching; separate delivery/reporting states | Phase 6 pass; current UAE technical specs | Adapter contracts; duplicate/reordered webhooks; simulated status labels; real sandbox only when supplied | NOT STARTED |
| 8 | Security/performance/integration tests; dependency scanning; rate limiting; recovery/fault injection; Postman suite; operational telemetry | Phases 1–7 pass | Agreed load/security criteria; no tenant leakage; backup restore; failure recovery | NOT STARTED |
| 9 | Docker deployment hardening; TLS/secrets/backup runbooks; environment separation; migration/rollback policy; controlled pilot and support plan | Phase 8 pass; hosting and approvals | Deployment/restore rehearsal; pilot UAT; formal business/security/regulatory/operations approval | NOT STARTED |

## Current blockers and decisions

- Formal SRS absent: working baseline is the pasted request; the PDF is an email reference. SRS reconciliation remains open.
- User chose a local identity provider for now; no corporate integration required at this stage.
- Docker executable/engine not found during inspection. Container-dependent acceptance must remain blocked until an engine is available.
- Official SDK not installed; sandbox credentials/authorization absent. No compliance or submission claims.
- No production connection is permitted by current authorization.

## Verification log

Phase 1: local gate PASSED (4 backend tests, 2 frontend tests, typecheck/build and live browser smoke). See docs/verification/PHASE1.md. Container execution remains a Phase 2 blocker.
