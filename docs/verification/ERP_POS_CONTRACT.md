# ERP/POS contract verification

Status: LOCAL CONTRACT GATE PASSED.

Implemented a versioned, entity-scoped intake boundary for ERP and POS producers:

- Source applications are explicitly registered per legal entity.
- Producers submit JSON invoices through POST /api/v1/legal-entities/{entity}/integrations/erp-pos/invoices.
- OAuth2/OIDC bearer access and the entity ENTITY_WRITE grant are required.
- Idempotency-Key is mandatory. Identical retries return 200 REPLAYED; new intake returns 202 ACCEPTED_FOR_LOCAL_PROCESSING.
- The existing invoice service owns decimal calculations, entity reference checks, duplicate source protection, audit events and transactional processing jobs.
- The contract is described by GET /api/v1/legal-entities/{entity}/integrations/erp-pos/contract.

Evidence:

- InvoiceIT includes registered-source acceptance, idempotent replay, unregistered-source rejection and cross-entity denial.
- Backend gate: 39 tests passed, zero failures, errors or skips.
- The backend container was rebuilt and /actuator/health returned UP.

This is a production-oriented API boundary, not a live connector to SAP, POS middleware or an ERP vendor. Those deployments still require partner-specific mapping, credentials, network policy and operational agreement.
