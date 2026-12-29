#!/bin/bash
# Usage: ./build.sh path/to/android-all-14.jar   (needs aapt, dalvik-exchange, zipalign, apksigner, JDK)
# SKULL_KEY_PASS must hold the password of skull.keystore; never commit that file.
set -euo pipefail
cd "$(dirname "$0")"; FW=$1; rm -rf build; mkdir -p build/{gen,classes,test}
S=src/com/skullsummoner
javac -d build/test $S/{Scene,Life,Motion,TapCounter}.java test/Check.java
java -cp build/test com.skullsummoner.Check build/poses.json
aapt package -f -m -J build/gen -M AndroidManifest.xml -S res -A assets -I "$FW" -F build/app.apk
javac --release 8 -Xlint:-options -cp "$FW" -d build/classes $S/*.java build/gen/com/skullsummoner/R.java
dalvik-exchange --dex --min-sdk-version=26 --output=build/classes.dex build/classes
(cd build && aapt add app.apk classes.dex)
zipalign -f -p 4 build/app.apk build/aligned.apk
[ -f skull.keystore ] || { echo "skull.keystore missing: updates must use the original key" >&2; exit 1; }
apksigner sign --ks skull.keystore --ks-pass env:SKULL_KEY_PASS --out SkullSummoner.apk build/aligned.apk
apksigner verify -v --min-sdk-version 26 SkullSummoner.apk | head -5
