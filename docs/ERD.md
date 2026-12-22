# Target relational model

This is a design, not evidence of implemented tables. Phase 2 introduces identity and master data first; later migrations add invoice and operational tables. UUID id is the primary key unless a junction's composite key is stated. `entity_id` is a required FK on every entity-owned row; enforce UNIQUE(entity_id,id) on referenced scoped objects and composite FKs from dependent rows. Never use cascade deletion for issued financial records.

```mermaid
erDiagram
  organization ||--o{ legalEntity : contains
  legalEntity ||--o{ branch : contains
  legalEntity ||--o{ application : integrates
  appUser ||--o{ membership : granted
  legalEntity ||--o{ membership : scopes
  role ||--o{ membership : assigns
  role ||--o{ rolePermission : has
  permission ||--o{ rolePermission : grants
  legalEntity ||--o{ customer : owns
  legalEntity ||--o{ product : owns
  legalEntity ||--o{ invoice : issues
  branch ||--o{ invoice : originates
  application ||--o{ invoice : supplies
  customer ||--o{ invoice : receives
  invoice ||--|{ invoiceItem : contains
  product o|--o{ invoiceItem : identifies
  invoice ||--o{ invoiceTax : summarizes
  invoiceItem o|--o{ invoiceTax : categorizes
  invoice o|--o{ invoice : adjusts
  legalEntity ||--o{ certificate : owns
  legalEntity ||--o{ integrationConfig : configures
  invoice ||--o{ regulatoryResponse : receives
  invoice ||--o{ documentArchive : archives
  invoice ||--o{ processingJob : enqueues
  processingJob ||--o{ retryAttempt : records
  integrationConfig ||--o{ webhookEvent : receives
  legalEntity ||--o{ auditLog : scopes
  legalEntity ||--o{ notification : receives
  legalEntity ||--o{ configurationVersion : versions
```

| Table | Keys, constraints and principal fields | Indexes |
|---|---|---|
| organization | id PK, code UNIQUE, name | code |
| legal_entity | id PK, organization_id FK, code UNIQUE within organization, name, country CHECK SA/AE, tax_identifier | organization_id |
| branch | id PK, entity_id FK, code UNIQUE per entity, name, address | entity_id |
| application | id PK, entity_id FK, code UNIQUE per entity, external_subject | entity_id, external_subject |
| app_user | id PK, issuer + subject UNIQUE, display_name, enabled | issuer + subject |
| role | id PK, code UNIQUE | code |
| permission | id PK, code UNIQUE | code |
| role_permission | role_id + permission_id composite PK/FKs | permission_id |
| membership | user_id + entity_id + role_id composite PK/FKs | entity_id + user_id |
| customer | id PK, entity_id FK, external_code UNIQUE per entity, name, tax_identifier, address | entity_id + name |
| product | id PK, entity_id FK, sku UNIQUE per entity, description, unit_code | entity_id + sku |
| invoice | id PK, entity_id FK, branch_id/customer_id/application_id composite FKs, UUID UNIQUE, source_number, idempotency_key, payload_digest, document_type CHECK, original_invoice_id scoped FK, issue_time, currency, totals NUMERIC, validation/submission/delivery/reporting states, version | UNIQUE(entity,application,source_number); UNIQUE(entity,application,idempotency_key); entity+issue_time+id; entity+status |
| invoice_item | id PK, invoice_id+entity_id FK, line_number UNIQUE per invoice, optional scoped product, quantity/unit_price NUMERIC(19,6), net/tax/gross NUMERIC(19,2), tax_category | invoice_id |
| invoice_tax | id PK, invoice_id+entity_id FK, optional item FK, category/rate/exemption, taxable/tax amounts NUMERIC | invoice_id + category |
| certificate | id PK, entity_id FK, EGS id, certificate serial, key_reference, encrypted credential reference, environment, validity, status | entity+EGS+environment; expires_at |
| integration_config | id PK, entity_id FK, provider, environment, version, enabled, secret_reference, delivery endpoint reference | UNIQUE(entity,provider,environment,version) |
| regulatory_response | id PK, entity_id/invoice_id scoped FK, attempt id, provider_reference, status/code, protected response archive FK, received_at | invoice_id+received_at; provider_reference |
| webhook_event | id PK, integration_id+entity_id scoped FK, provider_event_id UNIQUE per integration, received_at, verified, processed_at, archive_ref | processed_at, received_at |
| processing_job | id PK, entity_id/invoice_id FK, event_type, unique event key, payload reference, available_at, lease_until, lease_owner, attempts, status | partial ready(status,available_at); lease_until |
| retry_attempt | id PK, entity_id/job_id scoped FK, attempt_number UNIQUE per job, request correlation, outcome, started_at, finished_at | job_id+attempt_number |
| audit_log | id PK, entity_id FK, actor subject, action, resource id, result, correlation_id, timestamp; append-only role | entity+timestamp; correlation_id |
| document_archive | id PK, entity_id/invoice_id scoped FK, object key UNIQUE, digest, media_type, size, retention_until, created_at | invoice_id+media_type |
| notification | id PK, entity_id FK, unique deduplication key, type, status, delivery attempts | entity+status |
| configuration_version | id PK, entity_id FK, name, version, nonsecret value, author, timestamp | UNIQUE(entity,name,version) |

Credit/debit notes are rows in invoice with document_type and original_invoice_id, not independent duplicated money tables. Purchase invoices use direction INBOUND. EGS counters/hash-chain state need a separate locked sequence record when the official onboarding model is finalized in Phase 4. Decimal scale and rounding must be confirmed against the applicable business rules before invoice migrations are finalized.
