#!/bin/zsh
# Builds Equilibrium.ipa for tools that sign apps with your own Apple ID.
#   tools/release/ipa.sh [output folder]
# Everyone who installs it would share a built-in Google client ID, so the one in Local.xcconfig
# is left out. To include one on purpose, set GOOGLE_CLIENT_ID.
set -euo pipefail
repo=${0:A:h:h:h}
out=${1:-$repo/build}
mkdir -p "$out"
out=${out:A}
cd "$repo/ios"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT

xcodegen generate --quiet
xcodebuild -project Equilibrium.xcodeproj -scheme Equilibrium -configuration Release \
  -destination 'generic/platform=iOS' -derivedDataPath "$work/dd" \
  CODE_SIGNING_ALLOWED=NO GOOGLE_CLIENT_ID="${GOOGLE_CLIENT_ID:-}" build | grep -E 'error:|BUILD'

mkdir "$work/Payload"
cp -R "$work/dd/Build/Products/Release-iphoneos/Equilibrium.app" "$work/Payload/"
app=$work/Payload/Equilibrium.app

# No identity, but the wishes of the app are written down. Signing tools read them to know
# that app and widgets share a folder.
app_id=$(/usr/libexec/PlistBuddy -c 'Print EQAppID' "$app/Info.plist")
sign() {
  # Names of functions and folders on this computer are of no use on a phone.
  strip -rSTx "$1/$(/usr/libexec/PlistBuddy -c 'Print CFBundleExecutable' "$1/Info.plist")" 2>/dev/null
  sed "s/\$(APP_ID)/$app_id/g" "$2" > "$work/entitlements.plist"
  codesign --force --sign - --entitlements "$work/entitlements.plist" "$1"
}
sign "$app/PlugIns/EquilibriumWidgets.appex" Widgets/EquilibriumWidgets.entitlements
sign "$app" App/Equilibrium.entitlements

(cd "$work" && zip -qry Equilibrium.ipa Payload)
mv "$work/Equilibrium.ipa" "$out/"
echo "$out/Equilibrium.ipa"
