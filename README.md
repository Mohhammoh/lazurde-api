# L’azurde E-Invoice Platform

Production-oriented project under incremental development. Current implementation is a development foundation, **not a tax-compliant production system**. No regulator or ASP submissions are enabled. The frontend displays clearly labeled planning figures, not actual invoices.

## Requirements and progress

Start with [development plan](DEVELOPMENT_PLAN.md), [requirements](docs/REQUIREMENTS.md), [architecture](docs/ARCHITECTURE.md), [ERD](docs/ERD.md), [traceability](docs/TRACEABILITY.md) and [technology choices](docs/TECHNOLOGY.md). The supplied PDF is correspondence; a formal SRS has not been provided. Tests gate every phase.

## Local prerequisites

Java 21 (local checks can also use supported JDK 24), Maven >=3.6.3, Node >=22.12, pnpm 11.25.0. Docker Engine with Compose is needed for PostgreSQL and container acceptance checks. No credentials are embedded. Use only synthetic data.

## Run backend and frontend

```sh
mvn -f backend/pom.xml spring-boot:run
```

In another terminal:

```sh
pnpm --dir frontend install --frozen-lockfile
pnpm --dir frontend dev
```

Frontend: http://127.0.0.1:5173. Backend: http://127.0.0.1:8090. Vite proxies `/api` to the backend. The phase 1 backend does not yet require a database. The UI shows unavailable if the backend cannot be reached and offers retry; it never manufactures regulatory success.

## Build and test

```sh
./scripts/check-phase1.sh
```

Set `PNPM_BIN` to an absolute pnpm executable if it is not in PATH. Individual checks:

```sh
mvn -B -ntp -f backend/pom.xml verify
pnpm --dir frontend test
pnpm --dir frontend build
```

## Development containers

Copy `.env.example` to `.env` and supply a unique development PostgreSQL password, then:

```sh
docker compose config --quiet
docker compose up --build -d
curl --fail http://127.0.0.1:8090/actuator/health
docker compose down
```

Do not use `down -v` unless discarding development data intentionally. Only loopback ports are published. Container startup is a separate gate and is not certified by a successful local build. Current Compose includes PostgreSQL for the upcoming persistence phase; phase 1 backend does not use it. Images are development tags; pin scanned image digests before pilot.

## Implemented API

| Method | Endpoint | Access | Behavior |
|---|---|---|---|
| GET | `/api/v1/platform/status` | Public | Non-sensitive development capabilities; NOT_VALIDATED; submissions false |
| GET | `/actuator/health` | Public | Minimal process health; no detailed diagnostics |
| GET | `/v3/api-docs` | Public development docs | Generated OpenAPI |
| GET | `/swagger-ui.html` | Public development docs | Swagger UI |

All other routes are denied in the foundation. Authentication and entity-scoped business APIs are Phase 2. Public development docs must be restricted before production deployment.

## Scope boundaries

Invoice intake, money/tax engine, UBL, signing, QR, official SDK checks, CSID onboarding, clearance/reporting, ASP integration and production deployment are **not implemented in Phase 1**. The roadmap tracks each explicitly. No private keys, real invoices or credentials belong in Git. Production requires regulatory, security, operational and business approval.
