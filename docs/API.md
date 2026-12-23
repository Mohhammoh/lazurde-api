# Core API contract (Phase 2)

Base `/api/v1`. JSON requests, bearer access tokens with issuer configured in `security.issuer`, audience `lazurde-api`, valid signature, expiry and subject. Local interactive login uses Keycloak Authorization Code with PKCE; no password grant for dashboard users. Core routes exist only with Spring profile `core`.

| Method | Route | Authorization | Request / result |
|---|---|---|---|
| GET | `/me` | Active provisioned user | subject, displayName, platformAdmin, entities |
| GET | `/organizations` | Platform admin | Array of id/code/name |
| POST | `/organizations` | Platform admin | `{code,name}` → 201 organization |
| GET | `/legal-entities` | Active user | Only granted entities; platform admin sees all |
| POST | `/legal-entities` | Platform admin | `{organizationId,code,name,country,taxIdentifier?}` → 201 entity |
| GET | `/legal-entities/{entity}` | ENTITY_READ | Entity DTO |
| PUT | `/legal-entities/{entity}` | ENTITY_WRITE | Entity input; organization cannot change |
| GET | `/legal-entities/{entity}/branches` | ENTITY_READ | Page envelope |
| POST | `/legal-entities/{entity}/branches` | ENTITY_WRITE | `{code,name}` → 201 branch |
| PUT | `/legal-entities/{entity}/branches/{id}` | ENTITY_WRITE | `{code,name}`; scoped lookup or 404 |
| GET | `/legal-entities/{entity}/customers` | ENTITY_READ | Page envelope |
| POST | `/legal-entities/{entity}/customers` | ENTITY_WRITE | `{externalCode,name,taxIdentifier?}` → 201 customer |
| PUT | `/legal-entities/{entity}/customers/{id}` | ENTITY_WRITE | Customer input; scoped lookup or 404 |
| GET | `/legal-entities/{entity}/members` | ACCESS_ADMIN | User ID, subject, displayName and role |
| POST | `/legal-entities/{entity}/members` | ACCESS_ADMIN | `{subject,displayName,role}` → 201; idempotent grant; current issuer only |
| DELETE | `/legal-entities/{entity}/members/{user}/{role}` | ACCESS_ADMIN | 204; self-revocation blocked |
| GET | `/legal-entities/{entity}/audit-events` | ENTITY_READ | Page of successful mutation metadata |

Pages: zero-based `page` default 0, `size` default 20, range 1–100. Result `{items,page,size,total}`. UUID IDs, uppercase code pattern `[A-Z0-9_-]{1,40}`, names 1–200 characters, country SA/AE. Tax identifiers are stored with length validation only at this stage; regulatory identifier validation is not claimed.

Roles: ENTITY_ADMIN = read/write/access administration; FINANCE = read/write; AUDITOR = read. Platform admin is an explicit server-side bootstrap grant, not a JWT role claim. Unprovisioned or disabled users receive 403. Entity membership IDs from client input do not establish authorization. Grant APIs cannot set platform administrator privileges.

Errors: 400 invalid DTO or paging; 401 absent/invalid bearer token; 403 no server-side grant; 404 scoped object missing; 409 duplicate code or invalid relation. DTO validation, conflict and permission errors use RFC-style ProblemDetail without raw SQL, credentials or submitted values. Default Spring errors are sanitized. Every successful business mutation writes an audit row in the same transaction. Denial audit, immutable DB audit roles, custom role administration and versioned system settings remain later hardening work.

No hard-delete routes for business master data. Country/name/tax changes are allowed in this initial phase, before invoices; effective-dated immutable issuer snapshots are required in Phase 3. Customer address and product APIs remain future work. OpenAPI is available with an authenticated bearer request to `/v3/api-docs` under core profile; Swagger UI auth bootstrap is not yet configured.

## Dashboard endpoints

All routes below are relative to `/api/v1/legal-entities/{entity}` and require entity read access unless noted.

| Method | Route | Result |
|---|---|---|
| GET | `/dashboard` | Invoice count and totals grouped by currency |
| GET | `/invoices?query=&type=&status=&page=0&size=20` | Scoped invoice page with optional source, document type and validation status filters |
| GET | `/invoices/{invoice}/preview.pdf` | Synthetic human-readable PDF preview |
| GET | `/dashboard/preferences` | Language, theme and timezone |
| PUT | `/dashboard/preferences` | Update preferences with ACCESS_ADMIN permission |
| GET | `/dashboard/integration` | Local simulation and submission capability flags |
| GET | `/dashboard/notifications` | Derived simulated notifications |
| GET | `/dashboard/invoices/{invoice}/delivery` | Simulated delivery status and reason when available |

The dashboard is available at `/dashboard`. Local simulated XML downloads use the Phase 5 archive endpoint when simulation is enabled.

## ERP/POS intake contract

Register an entity-owned producer with `POST /api/v1/legal-entities/{entity}/source-applications`.
ERP and POS systems submit invoices to `POST /api/v1/legal-entities/{entity}/integrations/erp-pos/invoices`
with an `Idempotency-Key` header. The request contains the registered `sourceApplication`,
`externalInvoiceNumber`, entity-scoped branch/customer identifiers, currency, optional note linkage,
and decimal line items. OAuth2/OIDC bearer tokens must have an entity-scoped `ENTITY_WRITE` grant.
The response is `202 Accepted` for a new local intake and `200 OK` with `REPLAYED` for an
identical idempotent retry. The contract is available at
`GET /api/v1/legal-entities/{entity}/integrations/erp-pos/contract`.
This is an intake boundary, not a live ERP connector or regulatory submission.

## Invoice intake and processing

Use `POST /api/v1/legal-entities/{entity}/invoices` with ENTITY_WRITE and an `Idempotency-Key` up to 160 characters. Send branchId, customerId, sourceSystem, sourceNumber, currency and an array of 1–200 lines. Each line carries description, quantity, unitCode, unitPrice, discount, taxCategory and taxRate. Send decimal strings with at most six fractional digits for quantities, prices and discounts, and four for rates. Net and tax amounts round per line to two decimals using HALF_UP. The server sums rounded lines. This is a development arithmetic policy.

An identical retry returns 200 and the original document. A new document returns 201. Conflicting reuse returns 409. CREDIT_NOTE and DEBIT_NOTE require originalInvoiceId and noteReason. The original must be an invoice matching entity, customer, currency and direction.

The invoice list returns summary rows. Filters include query, type, status, branch, customer, from, to, minimum, maximum and processing. Dates are inclusive UTC dates. Fetch full lines and taxes with `GET /invoices/{invoice}` relative to the entity. Append `/processing` for status, attempt count, reason, SDK result and archive availability. The branch and customer list APIs accept a name query and page/size. The audit endpoint accepts UTC from/to dates and returns actor and resource IDs.

Under the entity's optional `/simulation` prefix, administrator credentials use POST `/credentials/renew` and GET `/credentials/active/csr`. GET `/credentials/active` shows current expiry. Invoice subroutes include POST or GET `/invoices/{invoice}/archive`, POST `/submit` (mode CLEARANCE or REPORTING, scenario ACCEPT, REJECT or TIMEOUT), POST `/reconcile` and GET `/history` or `/status` on that invoice. All results are synthetic.
