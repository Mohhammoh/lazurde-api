#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
docker info >/dev/null
scripts/mvn.sh verify
docker build --target build -t lazurde-dashboard-test frontend
docker run --rm lazurde-dashboard-test pnpm exec vitest run --maxWorkers=1
node scripts/check-phase6-browser.cjs
echo 'Phase 6 local dashboard checks passed.'
