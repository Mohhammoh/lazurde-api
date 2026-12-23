#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
# Avoid cloud-sync conflict copies of generated class/JAR files on macOS Documents.
args=()
if [ "$(uname -s)" = Darwin ]; then
  args+=("-Dlazurde.buildDir=${LAZURDE_BUILD_DIR:-$HOME/.cache/lazurde-einvoice/backend}")
fi
exec mvn -B -ntp -f backend/pom.xml "${args[@]}" "$@"
