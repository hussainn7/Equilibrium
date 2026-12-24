#!/bin/zsh
# Builds a signed Equilibrium.apk. The key is described in android/keystore.properties:
#   storeFile=/path/to/release.jks
#   storePassword=…
#   keyAlias=…
#   keyPassword=…
#   tools/release/apk.sh [output folder]
set -euo pipefail
repo=${0:A:h:h:h}
out=${1:-$repo/build}
mkdir -p "$out"
out=${out:A}
cd "$repo/android"

[[ -f keystore.properties ]] || { echo "android/keystore.properties is missing"; exit 1; }
./gradlew -q :app:assembleRelease
cp app/build/outputs/apk/release/app-release.apk "$out/Equilibrium.apk"
echo "$out/Equilibrium.apk"
