#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
: "${ANDROID_HOME:?}" "${KEYSTORE:?}" "${KS_PASS:?}"
BT=${BT:-"$ANDROID_HOME/build-tools/35.0.0"}
API=${API:-"$ANDROID_HOME/platforms/android-35/android.jar"}
OUT=$(mktemp -d)
mkdir -p "$OUT"/{classes,gen}
"$BT/aapt2" compile --dir res -o "$OUT/res.zip"
"$BT/aapt2" link -I "$API" --manifest AndroidManifest.xml --java "$OUT/gen" -o "$OUT/base.apk" "$OUT/res.zip"
javac --release 11 -encoding UTF-8 -cp "$API" -d "$OUT/classes" src/*.java "$OUT/gen/io/simaprivet/planner/R.java"
jar cf "$OUT/classes.jar" -C "$OUT/classes" .
"$BT/d8" --min-api 29 --lib "$API" --output "$OUT" "$OUT/classes.jar"
(cd "$OUT" && jar uf base.apk classes.dex)
"$BT/zipalign" -f 4 "$OUT/base.apk" "$OUT/aligned.apk"
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass env:KS_PASS --out "${APK:-Planner.apk}" "$OUT/aligned.apk"
"$BT/apksigner" verify --verbose "${APK:-Planner.apk}"
