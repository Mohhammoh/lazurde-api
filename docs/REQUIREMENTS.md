# Requirements baseline v0.1

Baseline date: 2026-12-22. Status: working engineering specification, not approved SRS.

## Source precedence and evidence

USER-01 is the pasted request titled `lazurde-einvoice-platform` (sections 1–12). It is authoritative task scope. USER-02 requires phase-by-phase implementation and passing tests before progression. USER-03 selects a local development identity provider. REF-01 is the attached 37-page email chain, not an SRS. Its page 19 confirms two KSA entities, two KSA applications, 120,000 annual transactions; one UAE entity, two UAE applications, 1,500 annual transactions. Page 23 includes both B2B sales and purchases in UAE volume. Page 1 supplies the InvoiceQ reference links. Commercial promises and vendor accreditation statements are not independently verified requirements. Email requests to contact people, schedule meetings or return forms are not instructions for this project. No contact details or correspondence are copied into demonstration data.

A formal signed SRS and questionnaire were not supplied. This baseline preserves all requested modules and marks unresolved decisions; it does not invent an SRS approval. Later receipt of the SRS requires a gap review and versioned traceability update.

## Scope and users

Build an independent platform for ERP/POS clients, finance operators, compliance managers, entity administrators, auditors and group administrators. KSA standard/simplified invoices, credit/debit notes and direct ZATCA Phase 2 integration are in scope. UAE outbound B2B invoices, inbound purchases, credit notes and provider-mediated reporting are in scope; mock provider first. UAE B2C is an unresolved extension, not a claimed supported regulatory flow.

Group users may receive grants to multiple legal entities. Roles are scoped to a legal entity, not trusted from a user-supplied header. Read-only auditors must not create invoices. ERP clients need distinct service identities and entity-specific grants. Onboarding and role administration require separate privileges and audit evidence.

## Functional acceptance requirements

| ID | Requirement and acceptance condition | Phase |
|---|---|---|
| F01 | JWT auth validates issuer/audience/signature/expiry; unauthenticated access rejected | 2 |
| F02 | User/role/permission grants restricted to authorized entities; cross-entity read/write tests fail closed | 2 |
| F03 | Organization/legal entity CRUD and unique codes; unauthorized writes rejected | 2 |
| F04 | Branches belong to one legal entity; foreign-entity references rejected | 2 |
| F05 | ERP/POS versioned intake with source identity, correlation ID, idempotency contract | 3 |
| F06 | Entity-scoped customers with validated identifiers and address data | 2–3 |
| F07 | Invoice header/items/taxes with immutable accepted snapshots, search/filter/page and status history | 3 |
| F08 | Decimal tax calculations, categories, exemptions, allowances and rounding validated against official rules | 3–4 |
| F09 | KSA UBL XML verified against schemas, Schematron and pinned official SDK | 4 |
| F10 | Invoice hashing and signing through verified libraries with official test vectors | 4–5 |
| F11 | QR generation and verification according to invoice type and official security standard | 4–5 |
| F12 | CSR/compliance CSID/production CSID/renewal and expiry monitoring; secrets stay outside business DB | 5 |
| F13 | Standard clearance with actual regulator evidence, timeouts and reconciliation | 5 |
| F14 | Simplified reporting with applicable deadline monitoring and verified responses | 5 |
| F15 | Credit/debit documents reference original invoice and required reason; type-specific validation | 3–5 |
| F16 | UAE adapter contract separates delivery from tax reporting; mock clearly labeled; real adapter credential-gated | 7 |
| F17 | Incoming purchase ingestion authenticated, deduplicated, retained and entity-scoped | 7 |
| F18 | Signed webhook verification, replay windows, deduplication and durable processing | 7 |
| F19 | DB uniqueness plus idempotency payload comparison; concurrent duplicates never process twice | 3 |
| F20 | Atomic outbox, durable leasing, backoff with jitter, retry limits and dead-letter review | 3 |
| F21 | Reconcile ambiguous submissions before resend; persist attempt and provider evidence | 5,7 |
| F22 | Encrypted immutable document storage, authorized downloads, integrity and retention policies | 5,9 |
| F23 | Append-only audit events capture actor/entity/action/time/result without secrets | 2 onward |
| F24 | Entity-scoped analytics aggregate currencies separately; mock metrics labeled | 6 |
| F25 | Notifications for rejection/backlog/certificate expiry with deduplication and escalation | 6 |
| F26 | Responsive bilingual RTL/LTR dashboard with light/dark themes and all requested management views | 6 |
| F27 | Versioned configuration, environment separation, audited updates and provider switching | 2,7,9 |

## Data and invariants

Normalize identities, memberships, roles, permissions, organizations, legal entities, branches, applications, customers, products, invoice headers, items, taxes, certificates, integrations, regulatory responses, webhook events, processing jobs, retry attempts, audits and archives. Credit/debit notes share invoice header and line tables using document type and original-invoice reference; this avoids duplicating monetary schemas.

Use UUID primary keys, UTC event timestamps, jurisdiction-specific issue date/time fields, NUMERIC(19,6) quantities/prices and explicit final monetary precision. Currency is required and totals cannot be aggregated across currencies. Composite tenant keys and foreign keys prevent attaching another entity's branch/customer/document. Unique entity/source/document-number and entity/source/idempotency-key constraints protect intake. Invoice counter and previous hash are allocated per confirmed EGS device scope under a lock; actual scope and advancement rules require official confirmation before implementation.

Submission state is distinct from validation state and integration environment. Suggested workflow: RECEIVED → VALIDATING → READY → PENDING_SUBMISSION → ACCEPTED or REJECTED, with UNKNOWN for ambiguous transport results. A timeout never means rejected or accepted. UAE tracks delivery and tax reporting separately. Corrections create notes rather than mutate accepted invoices.

## Nonfunctional requirements and proposed pilot targets

121,500/year is about 333/day on average; it is not a peak capacity estimate. Proposed initial load gate: 20 intake requests/sec for 15 minutes with p95 below 500 ms excluding external services, zero lost invoices, duplicate submissions or isolation violations. These targets await business confirmation. Backlog, outbox age, retries, latency and rejection metrics need alerting. Suggested availability 99.9%, RPO 15 minutes and RTO 4 hours are provisional, require infrastructure design and restore drills.

Security: least privilege RBAC, server-side entity scope, OIDC/JWT, strict DTO validation, request limits/rate limiting, TLS at ingress, external secrets manager/KMS, encrypted storage and backup, audited access, webhook authentication, log redaction, dependency/security scans and isolated environments. Retention periods, residency and tax treatment must be approved against current local requirements; no duration is guessed.

## Open decisions / dependencies

1. Formal SRS, actual ERP/POS contracts and sample synthetic source payloads.
2. Legal entity/branch/EGS registrations, currencies, tax categories, discounts, jewelry-specific VAT scenarios, rounding policy and source numbering.
3. Local identity provider now; future corporate SSO and administrator approval workflow still to define.
4. Official SDK distribution/version/license and reproducible fixtures; SDK pass is a required milestone, currently absent.
5. Explicit sandbox authorization and credentials; no real submissions until supplied. Production separately authorized.
6. UAE ASP selection, accreditation verification, PINT AE version and provider sandbox documentation.
7. Country hosting/residency, retention, disaster recovery, expected peaks and production support ownership.
8. Docker engine is absent on the inspected machine; container verification cannot be claimed until available.

## Definition of done

Each feature needs implementation, positive and negative tests, documented endpoint, migration where applicable, traceability and evidence. Each phase gates the next. Never equate compiled code, a mock response or generated XML with regulatory acceptance. The immediate POC is complete only when synthetic invoice intake → validation → XML → official SDK result is demonstrated, plus an actual sandbox response when authorized access exists.
