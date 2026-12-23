#!/usr/bin/env bash
# Run locally with JDK and Android SDK build-tools on PATH, outside the repository.
# Standalone installations only. Never mix local signing and GitHub signing.
set -euo pipefail
: "${LOCAL_ONLY:?Use the publish job for GitHub updates. Set LOCAL_ONLY=1 only for an independent signing identity.}"
umask 077
: "${1:?Usage: bash sign-local.sh path/to/candidate.apk}"
apk=$(realpath "$1")
out="${apk%.apk}-personal.apk"
key="$HOME/.sumire-personal/sumire.p12"
[[ ! -e "$out" ]] || { echo "Output exists: $out"; exit 1; }
for tool in apksigner keytool aapt; do command -v "$tool" >/dev/null; done
apksigner verify "$apk"
info=$(aapt dump badging "$apk")
grep -F "package: name='com.kazumaproject.markdownhelperkeyboard.shimezii.lab'" <<<"$info"
grep -F "native-code: 'arm64-v8a'" <<<"$info"
mkdir -p "$(dirname "$key")"
if [[ ! -e "$key" ]]; then
  echo "New signing key: $key. Back up this file and its password privately."
  keytool -genkeypair -keystore "$key" -storetype PKCS12 -alias sumire -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=Sumire Personal"
fi
apksigner sign --ks "$key" --ks-key-alias sumire --out "$out" "$apk"
apksigner verify --verbose --print-certs "$out"
echo "$out"
