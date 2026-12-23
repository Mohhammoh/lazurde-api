# Phase 5 verification

Status: IN PROGRESS. Local simulation is available and tested. The real ZATCA sandbox gate remains blocked pending authorized access and test credentials.

## Local implementation

- A disabled-by-default simulation issues synthetic CSRs and encrypted PKCS#12 keys using Bouncy Castle. The self-signed certificate is test material. Renewal retires the previous credential and the active credential reports expiry and a seven-day warning.
- Entity-scoped archives use AES-256-GCM with a random nonce and entity/invoice associated data. Downloads require entity read permission. Archived content is immutable.
- Simulated clearance and reporting support acceptance, rejection and timeout. Reconciliation resolves a simulated unknown outcome and records history. Replays preserve the existing delivery.
- No network client or production submission is enabled. Every delivery response includes `SIMULATED` and invoice regulatory status remains `NOT_VALIDATED`.

## Local checks

Run `scripts/check-phase5-local.sh` with PostgreSQL Testcontainers available. On the configured macOS setup, first source `scripts/local-runtime.sh`. The integration tests cover CSR signature verification, renewal, expiry rejection, encrypted archive retrieval, cross-entity denial, rejection replay, timeout reconciliation and unsafe XML rejection.

The local gate passed on 2026-12-23 with 13 unit tests and 25 PostgreSQL integration tests, including four `SimulatedAuthorityIT` tests. There were zero failures, errors or skips. The gate log was written to `/tmp/lazurde-phase5-final.log`.

## Enable the local simulation

Set these environment variables in the local backend process. Keep secret values outside version control.

- `LOCAL_SIMULATION_ENABLED=true`
- `LOCAL_SIMULATION_KEY_DIRECTORY` points to a dedicated directory with permissions 0700.
- `LOCAL_SIMULATION_KEY_PASSWORD` contains a password of at least 16 characters.
- `LOCAL_SIMULATION_ARCHIVE_KEY` contains a base64-encoded random 32-byte key.

The vault uses POSIX file permissions. Back up the archive key separately. Losing it prevents archive recovery. The simulation endpoints are under `/api/v1/legal-entities/{entity}/simulation` and require the existing entity permissions. Use synthetic records and UBL XML only.

## Remaining sandbox acceptance

Obtain authorized access to the [ZATCA developer sandbox and API documentation](https://www.zatca.gov.sa/en/E-Invoicing/SystemsDevelopers/ComplianceEnablementToolbox/Documents/Developer%20Portal%20User%20Manual.pdf). Confirm the current API contracts and test credentials through an approved secret channel. Implement the real onboarding and renewal exchanges, then exercise clearance, reporting and ambiguous-response reconciliation in that sandbox. The local CSR subject and self-signed certificate are synthetic and cannot be used as ZATCA credentials. Production submissions require separate authorization.
