#!/usr/bin/env bash
set -euo pipefail
DIR="$(cd "$(dirname "$0")/.." && pwd)"
mkdir -p "$DIR/keystore"
keytool -genkeypair -v \
  -keystore "$DIR/keystore/inkshelf-release.jks" \
  -alias inkshelf -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass inkshelf2026 -keypass inkshelf2026 \
  -dname "CN=InkShelf, OU=FurryGameHub, O=ClearBlue, L=CN, C=CN"
