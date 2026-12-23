#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
if ! docker info >/dev/null 2>&1; then
  if command -v colima >/dev/null; then
    source scripts/local-runtime.sh
    colima start lazurde --mount none --cpu 2 --memory 4 --disk 25 --activate=false --ssh-config=false
  else
    echo 'Start Docker Desktop or another local Docker engine first.' >&2
    exit 1
  fi
fi
if [ ! -f .env ]; then python3 scripts/init-local-env.py; fi
docker compose -f compose.yaml -f compose.core.yaml config --quiet
docker compose -f compose.yaml -f compose.core.yaml up --build -d
for url in http://127.0.0.1:8090/actuator/health http://127.0.0.1:8180/realms/lazurde-dev/.well-known/openid-configuration; do
  ready=false
  for attempt in $(seq 1 60); do
    if curl -fsS "$url" >/dev/null 2>&1; then ready=true; break; fi
    sleep 2
  done
  if [ "$ready" != true ]; then echo "Service did not become ready: $url" >&2; exit 1; fi
done
python3 scripts/setup-demo.py
printf '%s\n' 'Open http://127.0.0.1:5173/workspace' 'Username: demo.operator' 'Use DEV_USER_PASSWORD from your private .env file.'
