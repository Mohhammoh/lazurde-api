#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
scripts/mvn.sh verify
echo 'Local simulation checks passed. Sandbox acceptance requires authorized ZATCA test credentials.'
