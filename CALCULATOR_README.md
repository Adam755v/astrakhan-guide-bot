# Calculator for Android

Native Android calculator written in Java. Supports addition, subtraction, multiplication, division, decimals, percent, sign toggle, clear and delete. The arithmetic parser observes operator precedence.

## Build
Requires JDK 17, Android SDK Platform 35 and Gradle 8.9.

```bash
gradle assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions builds this branch automatically and uploads the debug APK as an artifact named `Calculator-debug-apk`.
