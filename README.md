# PUKEY GODDESS SHOT TRICK — Android fan-game prototype

An offline Android prototype inspired by the gothic neon atmosphere and Famm Sul character reference supplied by the project owner.

## Current playable build

- Portrait Android app (minSdk 24, Java 17, Android Gradle Plugin 8.7.3).
- Offline HTML5 game packaged inside a native Android WebView.
- Three-stage tactical sigil duel with randomized rune choices.
- Five rune effects, a focus resource, reveal and barrier abilities.
- Between-stage upgrade choices.
- Local win counter saved on the device.
- The supplied reference image is cropped to a portrait area and embedded locally; the app makes no network requests.

## Controls

Tap one of the three sealed sigils. Use Insight to reveal them before choosing, or spend focus on a Barrier. Complete all three stages. Between stages, choose one upgrade.

## Build

GitHub Actions workflow: `.github/workflows/android.yml`

The workflow runs `gradle clean assembleDebug` and uploads the debug APK as `Pukey-Goddess-Android-debug`.

This is a non-commercial fan prototype. The original image supplied in the conversation remains credited to its respective creator; no additional third-party artwork is bundled.
