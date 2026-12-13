# NIMACT Browser — Android Edition

## Build APK & AAB
From `ANDROID/` (or repository root):
```bash
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease
./gradlew :app:bundleRelease
```

## Signing Configuration
Configure environment variables before running release builds (never commit signing keys or passwords):
- `KEYSTORE_PATH`: Path to `.jks` upload keystore
- `STORE_PASSWORD`: Keystore password
- `KEY_PASSWORD`: Key alias (`upload`) password
