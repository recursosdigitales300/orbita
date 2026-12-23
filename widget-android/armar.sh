#!/bin/bash
# Arma el instalador sin Gradle ni librerías. Uso: armar.sh salida.apk [url de prueba]
# Firma con $FIRMA_ARCHIVO y $FIRMA_CLAVE; si no están, con una firma de prueba.
set -euo pipefail
SALIDA=$(realpath -m "$1"); PRUEBA="${2:-}"; cd "$(dirname "$0")"
BT=$(ls -d "$ANDROID_HOME"/build-tools/3[56].* | sort -V | tail -1); JAR=$ANDROID_HOME/platforms/android-35/android.jar
T=$(mktemp -d); mkdir -p "$T"/{gen/ar/orbita/widget,clases,dex}
dato(){ sed -nE "s/.*$1: *'([^']+)'.*/\1/p" ../config.js; }
URL=${PRUEBA:-$(dato supabaseUrl)}; CLAVE=$(dato supabaseKey); [ -n "$URL" ] && [ -n "$CLAVE" ]
echo "package ar.orbita.widget; class Config { static final String URL = \"${URL%/}\", CLAVE = \"$CLAVE\", APP = \"https://recursosdigitales300.github.io/orbita/\"; }" > "$T/gen/ar/orbita/widget/Config.java"
cp AndroidManifest.xml "$T/"; [ -z "$PRUEBA" ] || sed -i 's/usesCleartextTraffic="false"/usesCleartextTraffic="true"/' "$T/AndroidManifest.xml"
"$BT/aapt2" compile --dir res -o "$T/res.zip"
"$BT/aapt2" link -I "$JAR" --manifest "$T/AndroidManifest.xml" --min-sdk-version 26 --target-sdk-version 35 --version-code "$(cat version)" --version-name "1.$(cat version)" --java "$T/gen" -o "$T/base.apk" "$T/res.zip"
javac -Xlint:-options -encoding UTF-8 -source 11 -target 11 -classpath "$JAR" -d "$T/clases" $(find src "$T/gen" -name '*.java')
"$BT/d8" --release --min-api 26 --lib "$JAR" --output "$T/dex" $(find "$T/clases" -name '*.class')
(cd "$T/dex" && zip -q "$T/base.apk" classes.dex)
"$BT/zipalign" -f 4 "$T/base.apk" "$T/lista.apk"
if [ -z "${FIRMA_ARCHIVO:-}" ]; then
  FIRMA_ARCHIVO=$T/prueba.p12; export FIRMA_CLAVE=prueba1; keytool -genkeypair -keystore "$FIRMA_ARCHIVO" -storetype PKCS12 -storepass $FIRMA_CLAVE -alias orbita -keyalg RSA -dname CN=prueba 2>/dev/null
fi
"$BT/apksigner" sign --ks "$FIRMA_ARCHIVO" --ks-type PKCS12 --ks-pass env:FIRMA_CLAVE --out "$SALIDA" "$T/lista.apk"
"$BT/apksigner" verify --print-certs "$SALIDA" | grep SHA-256; ls -l "$SALIDA"
