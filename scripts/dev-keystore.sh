#!/usr/bin/env bash
# DEV ONLY: creates a throwaway release keystore (.dev/dev-release.jks) and keystore.properties so
# `assembleRelease` produces a signed APK for testing the APK portal locally. This is NOT the owner's
# release key: production APKs must be signed with the owner's own keystore (kept outside git).
# Runs inside the Android build image (keytool):
#   docker run --rm -u "$(id -u):$(id -g)" -v "$PWD":/workspace buscore-android-build scripts/dev-keystore.sh
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p .dev && chmod 700 .dev
if [ -s .dev/dev-release.jks ]; then echo "dev keystore exists"; exit 0; fi
PASS=$(head -c 24 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 24)
keytool -genkeypair -keystore .dev/dev-release.jks -storepass "$PASS" -keypass "$PASS" -alias buscore-dev \
  -keyalg RSA -keysize 3072 -validity 3650 -dname "CN=BusCore DEV (not for production)" >/dev/null 2>&1
(umask 077; printf 'storeFile=.dev/dev-release.jks\nstorePassword=%s\nkeyAlias=buscore-dev\nkeyPassword=%s\n' "$PASS" "$PASS" > keystore.properties)
keytool -list -v -keystore .dev/dev-release.jks -storepass "$PASS" -alias buscore-dev 2>/dev/null \
  | awk -F': ' '/SHA256:/{gsub(":","",$2); print tolower($2); exit}' > .dev/release-cert-sha256
echo "dev keystore created; cert SHA-256 $(cat .dev/release-cert-sha256)"
