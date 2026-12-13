# Signed Release Build Guide (`ak luncher`)

Because no JDK/keytool is installed in the build workstation used to scaffold this repo, generate your upload/release keystore once on your developer machine and build the signed release artifacts:

## 1. Generate Release Keystore
```powershell
keytool -genkeypair -v -keystore ak-release.jks -alias ak-launcher-key -keyalg RSA -keysize 2048 -validity 10000
```

## 2. Configure `keystore.properties`
Copy `keystore.properties.example` to `keystore.properties` (already gitignored) and fill in your passwords:
```properties
storeFile=ak-release.jks
storePassword=YOUR_STORE_PASSWORD
keyAlias=ak-launcher-key
keyPassword=YOUR_KEY_PASSWORD
```

## 3. Build Signed Release AAB & APK (with R8 + Resource Shrinking)
```powershell
./gradlew testDebugUnitTest bundleRelease assembleRelease
```

Outputs:
- Play Store App Bundle: `app/build/outputs/bundle/release/app-release.aab`
- Signed APK: `app/build/outputs/apk/release/app-release.apk`
