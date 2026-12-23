#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
: "${ZATCA_SDK_HOME:?Set ZATCA_SDK_HOME to the local SDK 3.0.8 folder}"
: "${ZATCA_JAVA:?Set ZATCA_JAVA to the SDK Java 11–14 executable}"
evidence=$(mktemp -d "${TMPDIR:-/tmp}/lazurde-phase4.XXXXXX")
printf 'Local evidence directory: %s\n' "$evidence"
export ZATCA_WRAPPER="$PWD/scripts/zatca_sdk_check.py"
LAZURDE_UBL_FIXTURE_DIR="$evidence" scripts/mvn.sh verify "-Dit.test=*IT,SdkWorkflowGate"
for fixture in INVOICE-standard INVOICE-simplified CREDIT_NOTE-standard CREDIT_NOTE-simplified DEBIT_NOTE-standard DEBIT_NOTE-simplified; do
  python3 scripts/zatca_sdk_check.py --sdk "$ZATCA_SDK_HOME" --java "$ZATCA_JAVA" \
    --xml "$evidence/$fixture.xml" --signed-output "$evidence/$fixture-signed.xml" \
    --report "$evidence/$fixture-report.json"
done
if python3 scripts/zatca_sdk_check.py --sdk "$ZATCA_SDK_HOME" --java "$ZATCA_JAVA" \
  --xml docs/verification/fixtures/invalid-invoice.xml --report "$evidence/invalid-report.json"; then
  echo 'Invalid fixture unexpectedly passed' >&2
  exit 1
fi
python3 - "$evidence/invalid-report.json" <<'PY'
import json, sys
with open(sys.argv[1]) as report:
    result = json.load(report)
if result['assessment'] != 'LOCAL_SDK_NOT_PASSED' or result['stages']['XSD'] != 'FAILED':
    raise SystemExit('Invalid fixture did not fail at XSD')
PY
echo 'Local Phase 4 SDK checks passed.'
