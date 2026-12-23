#!/usr/bin/env bash
# Source this from the repository root when using the project's macOS Colima runtime.
export DOCKER_HOST="unix://${HOME}/.colima/lazurde/docker.sock"
if [ -d "$PWD/.tools/docker" ]; then export DOCKER_CONFIG="$PWD/.tools/docker"; fi
export TESTCONTAINERS_DOCKER_SOCKET_OVERRIDE=/var/run/docker.sock
