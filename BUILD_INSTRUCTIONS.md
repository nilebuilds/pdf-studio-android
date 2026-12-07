# Build instructions
Requirements: JDK 17, Android SDK (platform 36, build-tools 36), Gradle 8.11.
1. Create local.properties with sdk.dir=/path/to/Android/sdk
2. Debug build: gradle assembleDebug
3. Release: create your OWN signing key (keytool -genkeypair ...) and keystore.properties
   (see app/build.gradle for the property names), then gradle assembleRelease.
The original signing key is NOT included. Package com.hasuna.pdfstudio, v1.2.1 (versionCode 4), minSdk 29, targetSdk 36.
Tests: gradle testDebugUnitTest. Docs: README.md, docs/. Store text: docs/STORE_LISTING.md.
