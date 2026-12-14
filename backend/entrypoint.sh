#!/bin/sh
set -e

if [ -n "$DSC_KEYSTORE_PATH" ] && [ ! -f "$DSC_KEYSTORE_PATH" ] && [ -n "$DSC_KEYSTORE_PASSWORD" ] && [ -n "$DSC_KEY_ALIAS" ]; then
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

exec java -XX:+UseContainerSupport -XX:MaxRAMPercentage=75.0 -Djava.security.egd=file:/dev/./urandom -jar /app/app.jar
