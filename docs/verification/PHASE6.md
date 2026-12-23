# Phase 6 verification

Status: local dashboard gate passed on 2026-12-23. Full rollout acceptance remains dependent on Phase 5 sandbox evidence and stable authority APIs.

## Delivered

- The authenticated dashboard is at `/dashboard`. It provides entity-scoped invoice creation, search, type and status filters, pagination, details and PDF previews.
- Master data views manage organizations, legal entities, branches and customers. Access management grants and revokes entity roles.
- Integration, certificate simulation, audit, notification and settings views use scoped APIs. Simulated delivery details are labeled explicitly.
- English and Arabic layouts support RTL, mobile navigation and light/dark themes. Entity preferences are stored with administrator authorization.
- XML download is available for existing local simulated archives when simulation is enabled. PDF downloads are development previews, not regulatory invoice PDFs.
- Summary totals are grouped by currency. Notifications currently cover simulated credential expiry and unresolved simulated deliveries.

## Evidence

`scripts/check-phase6-local.sh` passed with 13 unit tests, 27 PostgreSQL integration tests, 6 frontend unit tests, a production frontend build and a live Chrome browser check. No tests were skipped.

The browser check exercised login, invoice creation, source search, PDF download, integrations, audit, mobile layout, Arabic RTL and theme switching. Backend tests cover scoped search, PDF parsing, settings authorization and invalid timezone rejection.

The browser check requires a running local stack, Chrome, the local development account in `.env`, and a synthetic entity with a branch and customer. Prepare these in `/workspace` first. It creates a synthetic invoice. The frontend tests run in the Docker build environment.

## Run

Start the local stack with `scripts/start-local.sh`. Source `scripts/local-runtime.sh` for the configured Colima runtime and run `scripts/check-phase6-local.sh` with Java, Maven, Node and Docker available.

The Phase 5 real sandbox gate remains open. No authority submission is enabled by the dashboard.
