#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
for doc in AGENTS.md DEVELOPMENT_PLAN.md README.md docs/REQUIREMENTS.md docs/ARCHITECTURE.md docs/ERD.md docs/TRACEABILITY.md docs/TECHNOLOGY.md docs/SOURCES.md; do
  test -s "$doc" || { echo "Missing: $doc"; exit 1; }
done
mvn -B -ntp -f backend/pom.xml verify
"${PNPM_BIN:-pnpm}" --dir frontend install --frozen-lockfile
"${PNPM_BIN:-pnpm}" --dir frontend test
"${PNPM_BIN:-pnpm}" --dir frontend build
git diff --check
