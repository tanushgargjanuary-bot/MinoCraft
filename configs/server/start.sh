#!/usr/bin/env bash
set -Eeuo pipefail

# Compatibility wrapper for deployments that preserve configs/server/ in the server root.
# The pinned production launcher lives in scripts/production-start.sh.
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd -P)"
exec bash "$ROOT/scripts/production-start.sh"
