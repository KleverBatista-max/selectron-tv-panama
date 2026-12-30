#!/bin/bash
# Compila y firma todo sin Gradle. Necesita JDK 17+, ANDROID_HOME con build-tools y plataformas 30 y 31.
# La llave propia se crea la primera vez en ~/.config/selectron-tv-panama (nunca en el repo).
set -eo pipefail
cd "$(dirname "$0")"
BT=$(ls -d "$ANDROID_HOME"/build-tools/* | tail -1); J30=$ANDROID_HOME/platforms/android-30/android.jar; J31=$ANDROID_HOME/platforms/android-31/android.jar
export PATH=${JAVA_HOME:+$JAVA_HOME/bin:}$PATH
F=${JK_FIRMA:-$HOME/.config/selectron-tv-panama}; mkdir -p "$F"; chmod 700 "$F"
if [ ! -f "$F/llave.p12" ]; then (umask 077; head -c 24 /dev/urandom | base64 | tr -d '\n' > "$F/clave")
  keytool -genkeypair -storetype PKCS12 -keystore "$F/llave.p12" -storepass:file "$F/clave" -alias jk -keyalg RSA -keysize 3072 -validity 12000 -dname "CN=Selectron TV Panama" 2>/dev/null; fi
rm -rf build; mkdir build
apk() { # nombre carpeta jar sdk "fuentes" [assets]
  local n=$1 d=$2 jar=$3 sdk=$4 src=$5 as=$6 b=build/tmp-$1 r=(); mkdir -p $b/{c,d}
  [ -d $d/res ] && "$BT/aapt2" compile --dir $d/res -o $b/r.zip && r=($b/r.zip)
  "$BT/aapt2" link "${r[@]}" -o $b/a.apk -I "$jar" --manifest $d/AndroidManifest.xml --min-sdk-version 28 --target-sdk-version $sdk ${as:+-A $as}
  if [ -n "$src" ]; then javac -nowarn -source 8 -target 8 -cp "$jar" -d $b/c $(find $src -name '*.java') 2>&1 | grep -v '^warning\|^Note\|^[0-9]* warning' || true
    "$BT/d8" --lib "$jar" --min-api 28 --output $b/d $(find $b/c -name '*.class'); (cd $b/d && zip -q ../a.apk classes.dex); fi
  "$BT/zipalign" -f 4 $b/a.apk $b/z.apk; "$BT/apksigner" sign --ks "$F/llave.p12" --ks-pass "file:$F/clave" --out build/$n.apk $b/z.apk; echo "OK build/$n.apk $(wc -c < build/$n.apk)"
}
C=apps/comun/src
as() { [ -d $1/assets ] && echo $1/assets || true; }
apk puente-tv apps/tv "$J31" 31 "apps/tv/src $C" "$(as apps/tv)"; apk puente-fire apps/fire "$J30" 30 "apps/fire/src $C" "$(as apps/fire)"
apk puente-ps5 apps/ps5 "$J30" 30 apps/ps5/src "$(as apps/ps5)"; apk puente-tvmenu apps/tvmenu "$J30" 30 apps/tvmenu/src "$(as apps/tvmenu)"; apk sin-barra apps/sin-barra "$J31" 35 ""
A=build/assets-tv; mkdir -p $A; cp sistema/* arranque/{logo.jpg,bootanimation.zip} ir/samsung.xml build/puente-tv.apk build/sin-barra.apk $A/
B=build/assets-fire; mkdir -p $B; cp build/puente-{fire,ps5,tvmenu}.apk $B/
apk Parche-JK-Selectron instalador "$J31" 31 instalador/src $A
mkdir -p build/f; cp -r instalador-fire/. build/f/; cp -r instalador/res build/f/
apk Parche-JK-FireTV build/f "$J30" 30 "instalador-fire/src instalador/src/panama/selectron/parche/Adb.java instalador/src/panama/selectron/parche/Pasos.java instalador/src/panama/selectron/parche/TablaIr.java instalador/src/panama/selectron/parche/Pantalla.java" $B
rm -rf build/tmp-* build/f build/assets-*
