#!/usr/bin/env bash
# Builds CyberDeck.apk on a machine that cannot build DroidDeck's Linux runtime (Windows, macOS):
# compiles this checkout, takes the prepared runtime (assets/, lib/) from the official DroidDeck APK of the
# same tag, renames the package to com.cyberdeck.launcher (DroidDeck's own variant mechanism) and signs it
# with CyberDeck's key. Needs JDK 17-23, the Android SDK, python3.
#
#   tools/cyberdeck/build_apk.sh <DroidDeck-<tag>.apk> [out.apk]
#
# Key: cyberdeck-release.p12 (alias cyberdeck) in the repo root, password CYBERDECK_STORE_PASSWORD in
# local.properties or the environment.
set -euo pipefail

die() { echo "error: $*" >&2; exit 1; }
here=$(cd "$(dirname "$0")" && { pwd -W 2>/dev/null || pwd; })
repo=$(cd "$here/../.." && { pwd -W 2>/dev/null || pwd; })
official=${1:?usage: build_apk.sh <DroidDeck-<tag>.apk> [out.apk]}
out=${2:-$repo/output/CyberDeck.apk}
python=${PYTHON:-python3}
command -v "$python" >/dev/null || python=python
BUILD_TOOLS=${BUILD_TOOLS:-$(ls -d "${ANDROID_HOME:-$LOCALAPPDATA/Android/Sdk}"/build-tools/* | sort -V | tail -1)}
ext=; [ -e "$BUILD_TOOLS/apksigner.bat" ] && ext=.bat
apksigner="$BUILD_TOOLS/apksigner$ext"
zipalign="$BUILD_TOOLS/zipalign"
KEY="$repo/cyberdeck-release.p12"
[ -s "$KEY" ] || die "no signing key at $KEY"
if [ -z "${CYBERDECK_STORE_PASSWORD:-}" ]; then
  CYBERDECK_STORE_PASSWORD=$(sed -n 's/^CYBERDECK_STORE_PASSWORD=//p' "$repo/local.properties" 2>/dev/null | tr -d '\r')
fi
[ -n "$CYBERDECK_STORE_PASSWORD" ] || die "CYBERDECK_STORE_PASSWORD is not set"
export CYBERDECK_STORE_PASSWORD

ndk=${NDK_VERSION:-$(ls "${ANDROID_HOME:-$LOCALAPPDATA/Android/Sdk}/ndk" | sort -V | tail -1)}
# Not a CI build: CI_BUILD stays false (CI mode needs app/build/packs from tools/packs/build.sh, Linux only).
(cd "$repo" && ./gradlew -PskipRust=true -PndkVersion="$ndk" -PpythonExecutable="$python" :app:assembleRelease \
  -x buildVkBridgeServer -x verifyRuntimeInputs -x lintVitalRelease -x lintVitalAnalyzeRelease)
local_apk=$(ls "$repo"/app/build/outputs/apk/release/*.apk | head -1)
config=$(find "$repo/app/build/generated" -path "*release*" -name BuildConfig.java | head -1)
! grep -q 'PACK_.*_SHA256 = ""' "$config" || die "a pack has no checksum in $config: pin it in tools/cyberdeck/packs.env"

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
"$python" "$here/graft.py" "$official" "$local_apk" "$work/grafted.apk"

P=com.droiddeck.launcher
pkg=com.cyberdeck.launcher
"$python" "$repo/tools/release/axml_rename.py" "$work/grafted.apk" "$work/renamed.apk" \
  "$P=$pkg" "$P.androidx-startup=$pkg.androidx-startup" "$P.logs=$pkg.logs" \
  "$P.pairingguide=$pkg.pairingguide" "$P.devicecode=$pkg.devicecode" "$P.pin=$pkg.pin" \
  "$P.documents=$pkg.documents" "$P.home=$pkg.home" "$P.agent=$pkg.agent" \
  "$P.vr_recovery=$pkg.vr_recovery" "$P.dualscreen=$pkg.dualscreen" "$P.typing=$pkg.typing" "$P.keeptop=$pkg.keeptop" \
  "$P.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION=$pkg.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"

sign() {
  "$apksigner" sign --ks "$KEY" --ks-type PKCS12 --ks-pass env:CYBERDECK_STORE_PASSWORD \
    --ks-key-alias cyberdeck --key-pass env:CYBERDECK_STORE_PASSWORD \
    --v1-signing-enabled true --v2-signing-enabled true --v3-signing-enabled true --v4-signing-enabled false \
    --out "$2" "$1"
  rm -f "$2.idsig"
}

companion=assets/shortcuts.apk
mkdir -p "$work/companion/assets"
"$python" -c "import sys,zipfile; open(sys.argv[3],'wb').write(zipfile.ZipFile(sys.argv[1]).read(sys.argv[2]))" \
  "$work/renamed.apk" "$companion" "$work/companion-in.apk"
sign "$work/companion-in.apk" "$work/companion/$companion"
"$python" - "$work/renamed.apk" "$work/companion/$companion" "$companion" <<'EOF'
import sys, zipfile
apk, signed, name = sys.argv[1:]
with zipfile.ZipFile(apk) as z:
    entries = [(i, z.read(i)) for i in z.infolist()]
with zipfile.ZipFile(apk, "w") as z:
    for info, data in entries:
        z.writestr(info, open(signed, "rb").read() if info.filename == name else data,
                   compress_type=zipfile.ZIP_STORED if info.filename == name else info.compress_type)
EOF

"$zipalign" -p -f 4 "$work/renamed.apk" "$work/aligned.apk"
mkdir -p "$(dirname "$out")"
sign "$work/aligned.apk" "$out"
"$apksigner" verify --min-sdk-version 26 "$out" >/dev/null || die "$out does not verify"
echo "CyberDeck ($pkg): $out"
