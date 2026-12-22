# Requirements traceability

Source IDs are defined in SOURCES.md. USER-01 §4 lists all 27 modules. A formal SRS identifier cannot be assigned until that document is provided. Acceptance details are in REQUIREMENTS.md.

| ID | Module | Source | Phase | Implementation / evidence | Status |
|---|---|---|---|---|---|
| F01 | Authentication and Authorization | USER-01 §4.1 | 2 | Planned; no completion evidence | PLANNED |
| F02 | User and Role Management | USER-01 §4.2 | 2 | Planned; no completion evidence | PLANNED |
| F03 | Organization and Legal Entity Management | USER-01 §4.3 | 2 | Planned; no completion evidence | PLANNED |
| F04 | Branch Management | USER-01 §4.4 | 2 | Planned; no completion evidence | PLANNED |
| F05 | ERP and POS Integration | USER-01 §4.5 | 3 | Planned; no completion evidence | PLANNED |
| F06 | Customer Management | USER-01 §4.6 | 2–3 | Planned; no completion evidence | PLANNED |
| F07 | Invoice Management | USER-01 §4.7 | 3 | Planned; no completion evidence | PLANNED |
| F08 | Tax Calculation and Validation | USER-01 §4.8 | 3–4 | Planned; no completion evidence | PLANNED |
| F09 | UBL XML Generation | USER-01 §4.9 | 4 | Planned; no completion evidence | PLANNED |
| F10 | Digital Signature and Cryptographic Hashing | USER-01 §4.10 | 4–5 | Planned; no completion evidence | PLANNED |
| F11 | QR Code Generation | USER-01 §4.11 | 4–5 | Planned; no completion evidence | PLANNED |
| F12 | ZATCA Onboarding and Certificate Management | USER-01 §4.12 | 5 | Planned; no completion evidence | PLANNED |
| F13 | ZATCA Clearance | USER-01 §4.13 | 5 | Planned; no completion evidence | PLANNED |
| F14 | ZATCA Reporting | USER-01 §4.14 | 5 | Planned; no completion evidence | PLANNED |
| F15 | Credit and Debit Notes | USER-01 §4.15 | 3–5 | Planned; no completion evidence | PLANNED |
| F16 | UAE ASP Integration Adapter | USER-01 §4.16 | 7 | Planned; no completion evidence | PLANNED |
| F17 | Incoming Purchase Invoice Management | USER-01 §4.17 | 7 | Planned; no completion evidence | PLANNED |
| F18 | Webhook Management | USER-01 §4.18 | 7 | Planned; no completion evidence | PLANNED |
| F19 | Duplicate Invoice Detection | USER-01 §4.19 | 3 | Planned; no completion evidence | PLANNED |
| F20 | Retry and Error Handling | USER-01 §4.20 | 3 | Planned; no completion evidence | PLANNED |
| F21 | Invoice Reconciliation | USER-01 §4.21 | 5,7 | Planned; no completion evidence | PLANNED |
| F22 | Secure Document Archiving | USER-01 §4.22 | 5,9 | Planned; no completion evidence | PLANNED |
| F23 | Audit Logs | USER-01 §4.23 | 2 onward | Planned; no completion evidence | PLANNED |
| F24 | Analytics and Reporting | USER-01 §4.24 | 6 | Planned; no completion evidence | PLANNED |
| F25 | Notification Management | USER-01 §4.25 | 6 | Planned; no completion evidence | PLANNED |
| F26 | Administrative Dashboard | USER-01 §4.26 | 6 | Planned; no completion evidence | PLANNED |
| F27 | System Configuration | USER-01 §4.27 | 2,7,9 | Planned; no completion evidence | PLANNED |

| Cross-cutting | Source | Delivery / evidence | Status |
|---|---|---|---|
| Architecture, ERD, roadmap, repo setup | USER-01 §§7,10–12 | ARCHITECTURE.md, ERD.md, DEVELOPMENT_PLAN.md; verification/PHASE1.md | Local foundation passed |
| Capacity and entity scope | USER-01 §1; REF-01 pp.19,23 | REQUIREMENTS.md; planned load gate | Designed |
| Official SDK proof | USER-01 §§5,12 | Phase 4 report required | Not run |
| Secure production rollout | USER-01 §9,12 | Phases 8–9 approval gates | Planned |
| Incremental test gates | USER-02 | scripts/check-phase1.sh; verification/PHASE1.md | Phase 1 passed |
| Local identity provider | USER-03 | Phase 2 OIDC development setup | Planned |
