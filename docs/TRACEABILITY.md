# Requirements traceability

Source IDs are defined in SOURCES.md. USER-01 §4 lists all 27 modules. A formal SRS identifier cannot be assigned until that document is provided. Acceptance details are in REQUIREMENTS.md.

| ID | Module | Source | Phase | Implementation / evidence | Status |
|---|---|---|---|---|---|
| F01 | Authentication and Authorization | USER-01 §4.1 | 2 | JWT tests, Keycloak realm and browser login; verification/PHASE2.md | PASSED |
| F02 | User and Role Management | USER-01 §4.2 | 2 | Grant/revoke and negative integration tests; verification/PHASE2.md | PASSED |
| F03 | Organization and Legal Entity Management | USER-01 §4.3 | 2 | Flyway schema, scoped API and PostgreSQL tests | PASSED |
| F04 | Branch Management | USER-01 §4.4 | 2 | Scoped CRUD API and PostgreSQL tests | PASSED |
| F05 | ERP and POS Integration | USER-01 §4.5 | 3 | Versioned ERP/POS intake contract, source-application registration, entity scoping and idempotent replay; docs/API.md | CHECKPOINT |
| F06 | Customer Management | USER-01 §4.6 | 2–3 | Scoped CRUD API and PostgreSQL tests | PASSED |
| F07 | Invoice Management | USER-01 §4.7 | 3 | Synthetic create/list/detail API, dashboard form and InvoiceIT | CHECKPOINT |
| F08 | Tax Calculation and Validation | USER-01 §4.8 | 3–4 | Demonstration decimal policy and InvoiceIT vectors; official rules Phase 4 | CHECKPOINT |
| F09 | UBL XML Generation | USER-01 §4.9 | 4 | Opt-in saved synthetic SAR workflow and six signed SDK fixtures, verification/PHASE4.md | CHECKPOINT |
| F10 | Digital Signature and Cryptographic Hashing | USER-01 §4.10 | 4–5 | SDK sample signing, simplified signature checks and chain storage, verification/PHASE4.md | CHECKPOINT |
| F11 | QR Code Generation | USER-01 §4.11 | 4–5 | SDK sample QR generation and simplified QR checks, verification/PHASE4.md | CHECKPOINT |
| F12 | ZATCA Onboarding and Certificate Management | USER-01 §4.12 | 5 | Synthetic CSR, encrypted key vault and renewal tests; real onboarding pending | CHECKPOINT |
| F13 | ZATCA Clearance | USER-01 §4.13 | 5 | Simulated clearance and reconciliation, verification/PHASE5.md | CHECKPOINT |
| F14 | ZATCA Reporting | USER-01 §4.14 | 5 | Simulated reporting and reconciliation, verification/PHASE5.md | CHECKPOINT |
| F15 | Credit and Debit Notes | USER-01 §4.15 | 3–5 | Linked notes, mandatory reason and currency/customer matching. See verification/STABILIZATION.md | CHECKPOINT |
| F16 | UAE ASP Integration Adapter | USER-01 §4.16 | 7 | Planned; no completion evidence | PLANNED |
| F17 | Incoming Purchase Invoice Management | USER-01 §4.17 | 7 | Planned; no completion evidence | PLANNED |
| F18 | Webhook Management | USER-01 §4.18 | 7 | Planned; no completion evidence | PLANNED |
| F19 | Duplicate Invoice Detection | USER-01 §4.19 | 3 | Source-number and idempotency conflicts in InvoiceIT | CHECKPOINT |
| F20 | Retry and Error Handling | USER-01 §4.20 | 3 | Local transactional worker with skip-locked selection, expiry recovery and bounded retries | CHECKPOINT |
| F21 | Invoice Reconciliation | USER-01 §4.21 | 5,7 | Simulated timeout reconciliation and history | CHECKPOINT |
| F22 | Secure Document Archiving | USER-01 §4.22 | 5,9 | Local encrypted archive and scoped download tests | CHECKPOINT |
| F23 | Audit Logs | USER-01 §4.23 | 2 onward | Core implementation and PostgreSQL integration tests; verification/PHASE2.md | PASSED |
| F24 | Analytics and Reporting | USER-01 §4.24 | 6 | Net outbound totals, monthly VAT and job counts; verification/PHASE6.md | CHECKPOINT |
| F25 | Notification Management | USER-01 §4.25 | 6 | Local backlog, failed jobs and simulated credential alerts; verification/PHASE6.md | CHECKPOINT |
| F26 | Administrative Dashboard | USER-01 §4.26 | 6 | Authenticated dashboard, responsive RTL and browser tests; verification/PHASE6.md | LOCAL GATE PASSED |
| F27 | System Configuration | USER-01 §4.27 | 2,7,9 | Entity dashboard preferences and integration status; verification/PHASE6.md | CHECKPOINT |

| Cross-cutting | Source | Delivery / evidence | Status |
|---|---|---|---|
| Architecture, ERD, roadmap, repo setup | USER-01 §§7,10–12 | ARCHITECTURE.md, ERD.md, DEVELOPMENT_PLAN.md; verification/PHASE1.md | Local foundation passed |
| Capacity and entity scope | USER-01 §1; REF-01 pp.19,23 | REQUIREMENTS.md; planned load gate | Designed |
| Official SDK proof | USER-01 §§5,12 | Six local SDK 3.0.8 signed fixtures and invalid fixture, verification/PHASE4.md | LOCAL GATE PASSED |
| Secure production rollout | USER-01 §9,12 | Phases 8–9 approval gates | Planned |
| Incremental test gates | USER-02 | scripts/check-phase1.sh through check-phase6-local.sh and verification/STABILIZATION.md | Local gates only |
| Local identity provider | USER-03 | Phase 2 OIDC development setup and browser login check | PASSED |
