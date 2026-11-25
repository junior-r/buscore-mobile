#!/usr/bin/env bash
# Copies the backend OpenAPI contract into contracts/ and records its hash in contracts.lock.
# Source: CONTRACTS_SOURCE (file path or https URL of a tagged backend release asset);
# default: the sibling checkout in the ~/dev/bus-core workspace.
#   CONTRACTS_SOURCE=... CONTRACTS_TAG=v0.2.0 scripts/pull-contracts.sh && ./gradlew :core:network:openApiGenerate
set -euo pipefail
cd "$(dirname "$0")/.."
SOURCE=${CONTRACTS_SOURCE:-../backend/contracts/openapi.json}
TAG=${CONTRACTS_TAG:-workspace-local}
TMP=$(mktemp)
trap 'rm -f "$TMP"' EXIT
case "$SOURCE" in
  https://*) curl -fsSL "$SOURCE" -o "$TMP" ;;
  *) cp "$SOURCE" "$TMP" ;;
esac
python3 -c 'import json,sys; v=json.load(open(sys.argv[1]))["openapi"]; sys.exit(0 if str(v).startswith("3.1") else f"expected OpenAPI 3.1, got {v}")' "$TMP"
mv "$TMP" contracts/openapi.json
trap - EXIT
SHA=$(sha256sum contracts/openapi.json | cut -d' ' -f1)
printf 'backend=%s\nopenapi.sha256=%s\n' "$TAG" "$SHA" > contracts.lock
echo "contracts pulled from $SOURCE (backend=$TAG, sha256=${SHA:0:12}…)"
