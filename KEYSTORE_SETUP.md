# Creating Your Own Release Signing Key

Never share or commit your keystore file or passwords. Memory keeps `keystore.properties` and `*.jks` in `.gitignore`.

## 1. Create the keystore on your computer

Run this command in a terminal (pick a strong password and store a backup in a password manager):

```bash
keytool -genkey -v \
  -keystore memory-release.jks \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000 \
  -alias memory-release
```

## 2. Fill in `keystore.properties`

1. Copy `keystore.properties.example` to `keystore.properties` in the project root.
2. Replace `CHANGE_ME_STORE_PASSWORD` and `CHANGE_ME_KEY_PASSWORD` with the passwords you chose.
3. Update `storeFile` if you saved `memory-release.jks` somewhere else.

## 3. Local Gradle signing snippet (outside AI Studio)

AI Studio keeps its own `signingConfigs` block in `app/build.gradle.kts` so cloud previews can install updates safely. When building your own personal release APK locally in Android Studio or on your computer, load `keystore.properties` in `signingConfigs.create("release")` using `java.util.Properties` and keep `memory-release.jks` backed up safely — losing the key means Android will not let you install updates over your existing Memory app.
