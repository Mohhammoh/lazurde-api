#!/bin/bash
set -euo pipefail
mkdir -p /opt/keycloak/data/import
cp /opt/keycloak/seed/lazurde-dev-realm.json /opt/keycloak/data/import/lazurde-dev-realm.json
exec /opt/keycloak/bin/kc.sh "$@"
