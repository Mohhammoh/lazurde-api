#!/bin/sh
set -eu

: "${BACKEND_URL:=http://backend:8090}"
: "${KEYCLOAK_URL:=http://keycloak:8080}"

export BACKEND_URL KEYCLOAK_URL
envsubst '${BACKEND_URL} ${KEYCLOAK_URL}' \
  < /etc/nginx/templates/default.conf.template \
  > /etc/nginx/conf.d/default.conf
