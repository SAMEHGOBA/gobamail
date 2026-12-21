# GobaMail build notes

Package: com.samgoba.gobamail
Label: جوبا ميل

## Signing
The keystore and its passwords live outside this repository and are never committed.
Gradle reads them from the environment as GOBAMAIL_STORE_PASSWORD and GOBAMAIL_KEY_PASSWORD.
Every future build must use the same key, otherwise Android refuses the update.

## Toolchain
Needs JDK 17 and Android SDK 34. Set JAVA_HOME, ANDROID_HOME and ANDROID_SDK_ROOT, export the
two signing variables above, then run `gradle :app:assembleRelease` in this directory.

Outputs: app/build/outputs/apk/release/app-<abi>-release.apk
versionCode = abi*1000 + version (arm64 = 2001 for v1.0)

## Mail stack
com.sun.mail:android-mail 1.6.7 (javax.mail) for IMAP + SMTP. No OAuth: Gmail/Microsoft need App Passwords.
