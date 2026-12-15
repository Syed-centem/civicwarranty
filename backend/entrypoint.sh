#!/bin/sh
set -e

if [ -n "$DSC_KEYSTORE_BASE64" ] && [ -n "$DSC_KEYSTORE_PATH" ]; then
  mkdir -p "$(dirname "$DSC_KEYSTORE_PATH")"
  printf '%s' "$DSC_KEYSTORE_BASE64" | base64 -d > "$DSC_KEYSTORE_PATH"
elif [ -n "$DSC_KEYSTORE_PATH" ] && [ ! -f "$DSC_KEYSTORE_PATH" ] && [ -n "$DSC_KEYSTORE_PASSWORD" ] && [ -n "$DSC_KEY_ALIAS" ]; then
  mkdir -p "$(dirname "$DSC_KEYSTORE_PATH")"
  keytool -genkeypair \
    -alias "$DSC_KEY_ALIAS" \
    -keyalg RSA \
    -keysize 2048 \
    -sigalg SHA256withRSA \
    -storetype PKCS12 \
    -keystore "$DSC_KEYSTORE_PATH" \
    -storepass "$DSC_KEYSTORE_PASSWORD" \
    -keypass "$DSC_KEYSTORE_PASSWORD" \
    -validity 3650 \
    -dname "CN=CivicWarranty Municipal DSC, OU=Public Works Engineering, O=CivicWarranty Authority, L=Bengaluru, ST=KA, C=IN"
fi

JAR_PATH="/app/extracted/civicwarranty-backend-1.0.0.jar"
if [ ! -f "$JAR_PATH" ]; then
  JAR_PATH="/app/app.jar"
fi

exec java \
  -XX:+UseContainerSupport \
  -XX:MaxRAMPercentage=75.0 \
  -XX:TieredStopAtLevel=1 \
  -Djava.security.egd=file:/dev/./urandom \
  -jar "$JAR_PATH"
