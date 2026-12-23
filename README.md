# L’azurde E-Invoice Platform

Production-oriented project under incremental development. Current implementation is a development foundation, **not a tax-compliant production system**. No regulator or ASP submissions are enabled. The authenticated dashboard uses local synthetic records. The root page is the original planning overview.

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

## Phase 2 core development mode

Core APIs and database migrations are available under the `core` Spring profile. See [API contract](docs/API.md). The default foundation profile remains runnable without PostgreSQL or an identity server. Phase 2 acceptance includes real PostgreSQL Testcontainers tests and local identity-provider login, not just compilation.

```sh
python3 scripts/init-local-env.py  # once; preserves existing .env
# macOS project runtime, if needed:
colima start lazurde --mount none --cpu 2 --memory 4 --disk 25 --activate=false --ssh-config=false
source scripts/local-runtime.sh
docker compose -f compose.yaml -f compose.core.yaml up --build -d
# After Keycloak and core backend are healthy:
python3 scripts/setup-demo.py
```

Open http://127.0.0.1:5173/workspace and sign in as `demo.operator` using `DEV_USER_PASSWORD` from your local `.env`. Use **Prepare synthetic test data** to create synthetic entities, branches and customers. Passwords are generated locally and never committed. Keycloak development server is bound to loopback and is not production configuration. It uses a persistent development data volume; use a dedicated PostgreSQL identity database and hardened settings before production.

For local Java instead of a backend container, export DATABASE_PASSWORD from your private `.env`, run the PostgreSQL/Keycloak containers, then `mvn -f backend/pom.xml spring-boot:run -Dspring-boot.run.profiles=core`. Never print the entire `.env` in logs. Browser tokens remain in memory; no tokens in localStorage.

```sh
./scripts/check-phase2.sh
```

## Current dashboard and local gates

Open [the dashboard](http://127.0.0.1:5173/dashboard) after starting the core stack. The local operator uses the development credentials described above. Use Invoices to add lines, create adjustments and view processing attempts. Earlier documents without an issue-time snapshot are retained for manual review. A local check never enables submission.

Run `scripts/check-phase3.sh` for PostgreSQL intake and worker tests. Run `scripts/check-phase4.sh` with the SDK setup in [Phase 4](docs/verification/PHASE4.md). Run `scripts/check-phase5-local.sh` for simulation and `scripts/check-phase6-local.sh` for the dashboard. The latter creates a synthetic invoice in the running development stack. See [current evidence](docs/verification/STABILIZATION.md).
