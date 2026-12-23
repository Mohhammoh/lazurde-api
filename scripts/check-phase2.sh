#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
docker info >/dev/null
./scripts/mvn.sh verify
"${PNPM_BIN:-pnpm}" --dir frontend test
"${PNPM_BIN:-pnpm}" --dir frontend build
docker compose -f compose.yaml -f compose.core.yaml config --quiet
git diff --check
