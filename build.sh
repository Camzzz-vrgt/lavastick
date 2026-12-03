#!/usr/bin/env bash
# LavaStick build — raw toolchain, no Gradle.
# Produces out/lavastick.apk signed with a local debug key.
set -e

ROOT="$(cd "$(dirname "$0")" && pwd)"
SDK="$ROOT/android-sdk"
BT="$SDK/build-tools/35.0.0"
AJAR="$SDK/platforms/android-35/android.jar"
JBR="/c/Program Files/Android/Android Studio/jbr/bin"
export PATH="$JBR:$PATH"
SRC="$ROOT/app/src/main"
OUT="$ROOT/out"
GEN="$OUT/gen"
CLASSES="$OUT/classes"
KS="$OUT/debug.keystore"

mkdir -p "$OUT" "$GEN" "$CLASSES"
rm -f "$OUT/lavastick.apk" "$OUT/lavastick-aligned.apk" "$OUT/res.zip" "$OUT/classes.dex"
rm -rf "$GEN"/* "$CLASSES"/*

echo "== aapt2 compile =="
"$BT/aapt2.exe" compile --dir "$SRC/res" -o "$OUT/res.zip"

echo "== aapt2 link =="
"$BT/aapt2.exe" link -o "$OUT/lavastick.apk" \
    --manifest "$SRC/AndroidManifest.xml" \
    -I "$AJAR" \
    --java "$GEN" \
    --min-sdk-version 22 \
    --target-sdk-version 22 \
    -A "$SRC/assets" \
    "$OUT/res.zip"

echo "== javac =="
find "$SRC/java" "$GEN" -name '*.java' | cygpath -w -f - > "$OUT/sources.txt"
"$JBR/javac.exe" -source 8 -target 8 -nowarn -Xlint:-options \
    -cp "$(cygpath -w "$AJAR")" -d "$(cygpath -w "$CLASSES")" \
    @"$(cygpath -w "$OUT/sources.txt")"

echo "== d8 =="
find "$CLASSES" -name '*.class' | cygpath -w -f - > "$OUT/classes.txt"
"$BT/d8.bat" --min-api 22 --output "$(cygpath -w "$OUT")" \
    --lib "$(cygpath -w "$AJAR")" @"$(cygpath -w "$OUT/classes.txt")"

echo "== pack dex into apk =="
cp "$OUT/lavastick.apk" "$OUT/lavastick-withdex.apk"
( cd "$OUT" && "$BT/aapt.exe" add lavastick-withdex.apk classes.dex > /dev/null )

echo "== zipalign =="
"$BT/zipalign.exe" -f 4 "$OUT/lavastick-withdex.apk" "$OUT/lavastick-aligned.apk"

if [ ! -f "$KS" ]; then
    echo "== debug keystore =="
    "$JBR/keytool.exe" -genkeypair -v -keystore "$KS" \
        -storepass android -keypass android -alias lavadebug \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=LavaStick Debug, OU=LavaStick, O=LavaStick, C=US" 2>/dev/null
fi

echo "== sign =="
"$BT/apksigner.bat" sign --ks "$KS" --ks-pass pass:android \
    --key-pass pass:android --out "$OUT/lavastick.apk" \
    "$OUT/lavastick-aligned.apk"

echo "== done: $OUT/lavastick.apk =="
ls -la "$OUT/lavastick.apk"
