# Architecture and decisions

## Target architecture (planned beyond the bootstrap)

```mermaid
flowchart LR
  erp["ERP and POS clients"] --> ingress["TLS ingress and rate limits"]
  ui["React administration UI"] --> ingress
  idp["OIDC identity provider"] --> ui
  ingress --> api["Spring Boot modular application"]
  idp --> api
  api --> db[("PostgreSQL: business data and atomic outbox")]
  db --> worker["Durable workers: leases, retry and reconciliation"]
  worker --> ksa["ZATCA adapter: sandbox gated"]
  worker --> uae["UAE ASP adapter: mock first"]
  worker --> archive["Encrypted document archive"]
  api --> audit["Audit and operational telemetry"]
  worker --> audit
```

## ADR-001: modular monolith

One deployable application with capability packages: identity, organization, customer, invoice, tax, documents, zatca, uae, jobs, webhooks, audit, reporting and configuration. The scale does not justify distributed transactions and a microservice fleet initially. Public application services and DTOs are module boundaries; repositories remain internal. Workers can become a separately deployed process later without changing the transactional outbox contract.

## ADR-002: PostgreSQL as durable transaction boundary

Invoice snapshot, idempotency record, outbox event and audit entry commit atomically. Workers claim eligible jobs with SELECT FOR UPDATE SKIP LOCKED, record a lease and release DB locks before remote I/O. Lease expiry recovers crashes. Remote delivery is at-least-once; provider idempotency and reconciliation are required. A DB transaction alone cannot guarantee exactly-once delivery to a remote authority.

## ADR-003: identity and tenant isolation

Local OIDC provider for development, user-selected; use Keycloak as the candidate implementation. Backend is an OAuth2 resource server, with JWT issuer/audience validation and server-side entity memberships. Production should use an approved corporate identity provider. No home-grown password store or token signing service. Authorization Code + PKCE for interactive users; client credentials for ERP/POS. Credentials must be provisioned through runtime secrets, not source-controlled realm exports. Browser tokens stay in memory; a later BFF/secure-cookie option requires explicit CSRF design.

Tenant IDs are query inputs, not authority. Every service checks membership before repository access. Composite FKs enforce entity consistency. Planned RLS is defense in depth and must use a non-owner role with FORCE ROW LEVEL SECURITY and transaction-local scope before being claimed. Avoid connection-pool tenant context leakage.

## ADR-004: regulatory isolation

Original canonical domain model; InvoiceQ is reference behavior only. Separate country mappings and adapter ports. No production endpoints configured in development. XML/signing/QR and SDK validation are future gated capabilities. Persist original SDK report, version, input digest and validation timestamp. Preserve regulator response separately from local validation and transport status. No mock adapter returns genuine ACCEPTED/CLEARED regulatory states.

## ADR-005: data, keys and document lifecycle

BigDecimal for money. Financial documents become immutable at issuance boundary, with exact submitted bytes archived. Sign via verified libraries and protected KMS/HSM-backed key access where supported. Persist certificate metadata and key references only. Plan object storage encryption, retention lock and audited download URLs; database blobs are not the long-term archive strategy.

## ADR-006: operations

Container deployments behind HTTPS ingress; PostgreSQL persistent storage, health/readiness checks, structured redacted logs, metrics and daily backups plus WAL/PITR according to approved RPO. Restore drills and key recovery are release gates. No production claim without security assessment and business/regulatory sign-off.

## Initial directory structure

```text
backend/
  pom.xml
  src/main/java/com/lazurde/einvoice/  # capability packages introduced in phase 2+
  src/main/resources/                # config and Flyway migrations
  src/test/java/com/lazurde/einvoice/
frontend/
  src/                               # React app and tests
infra/                               # containers, development identity setup
scripts/                             # phase acceptance gates
 docs/                               # requirements, architecture, ERD, evidence
AGENTS.md
DEVELOPMENT_PLAN.md
README.md
compose.yaml
```
