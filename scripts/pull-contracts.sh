#!/usr/bin/env bash
# Copies the backend OpenAPI contract and the 3D parts catalog (parts.v1) into contracts/, records
# their hashes in contracts.lock and writes the catalog as a script for the offline circuit viewer.
# Source: CONTRACTS_SOURCE (file path or https URL of a tagged backend release asset);
# default: the sibling checkout in the ~/dev/bus-core workspace.
#   CONTRACTS_SOURCE=... CONTRACTS_TAG=v0.2.0 scripts/pull-contracts.sh && ./gradlew :core:network:openApiGenerate
set -euo pipefail
cd "$(dirname "$0")/.."
SOURCE=${CONTRACTS_SOURCE:-../backend/contracts/openapi.json}
PARTS_SOURCE=${PARTS_SOURCE:-../backend/contracts/visual/parts.v1.json}
TAG=${CONTRACTS_TAG:-workspace-local}
TMP=$(mktemp)
PTMP=$(mktemp)
trap 'rm -f "$TMP" "$PTMP"' EXIT
fetch() {
  case "$1" in
    https://*) curl -fsSL "$1" -o "$2" ;;
    *) cp "$1" "$2" ;;
  esac
}
fetch "$SOURCE" "$TMP"
fetch "$PARTS_SOURCE" "$PTMP"
python3 -c 'import json,sys; s=json.load(open(sys.argv[1])).get("schema"); sys.exit(0 if s=="parts.v1" else f"expected parts.v1, got {s}")' "$PTMP"
python3 -c 'import json,sys; v=json.load(open(sys.argv[1]))["openapi"]; sys.exit(0 if str(v).startswith("3.1") else f"expected OpenAPI 3.1, got {v}")' "$TMP"
mv "$TMP" contracts/openapi.json
mv "$PTMP" contracts/parts.v1.json
trap - EXIT
# The viewer page loads the catalog as a classic script (file:// pages cannot fetch JSON).
VIEWER=feature/session/src/main/assets/circuit
{ printf 'window.PARTS='; cat contracts/parts.v1.json; printf ';\n'; } > "$VIEWER/parts.js"
SHA=$(sha256sum contracts/openapi.json | cut -d' ' -f1)
PSHA=$(sha256sum contracts/parts.v1.json | cut -d' ' -f1)
printf 'backend=%s\nopenapi.sha256=%s\nparts.sha256=%s\n' "$TAG" "$SHA" "$PSHA" > contracts.lock
echo "contracts pulled from $SOURCE (backend=$TAG, sha256=${SHA:0:12}…, parts=${PSHA:0:12}…)"
