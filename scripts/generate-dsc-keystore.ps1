param(
    [string]$OutPath = "certs/civicwarranty-dsc.p12",
    [string]$Password = "changeit-dsc-pass",
    [string]$Alias = "civicwarranty-dsc"
)

$dir = Split-Path -Parent $OutPath
if ($dir -and -not (Test-Path $dir)) {
    New-Item -ItemType Directory -Path $dir -Force | Out-Null
}

$keytool = Join-Path "C:\Program Files\Java\jdk-21.0.12.1\bin" "keytool.exe"
if (-not (Test-Path $keytool)) {
    $keytool = "keytool"
}

& $keytool -genkeypair `
    -alias $Alias `
    -keyalg RSA `
    -keysize 2048 `
    -sigalg SHA256withRSA `
    -storetype PKCS12 `
    -keystore $OutPath `
    -storepass $Password `
    -keypass $Password `
    -validity 3650 `
    -dname "CN=CivicWarranty Municipal DSC, OU=Public Works Engineering, O=CivicWarranty Authority, L=Bengaluru, ST=KA, C=IN"

Write-Host "Generated PKCS#12 DSC keystore at $OutPath"
