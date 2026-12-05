# SkyPlus Shopping

Personal shopping planner for Android — item list, budget, and what was actually spent.
Offline first: every list and every budget stays on the phone, no internet needed.

- applicationId: `com.skyplus.shopping` (permanent — do not change)
- versionCode: 1 · versionName: 1.0.0
- minSdk 24 · targetSdk 35 · Kotlin + Jetpack Compose + Room + DataStore

## Build

There is no Gradle wrapper jar in the repo; CI provisions Gradle 8.9 itself.
Locally, open the folder in Android Studio (it will generate the wrapper), or:

```
gradle :app:assembleDebug
```

CI: `.github/workflows/build-apk.yml` builds the debug APK on every push to `main`
and uploads it as the artifact `skyplus-shopping-debug-apk`.

## Roadmap

1. v1 (this build) — offline list, budget, purchase tracking, mobile number in profile.
2. v2 — Google Sign-In (needs a Firebase project + release SHA-1 fingerprint).
3. v3 — AWS sync backend, keeping offline as the primary path.
4. v4 — signed release AAB, Play Store listing, in-app update.

## Notes

- `versionCode` must increase by 1 for every Play Store upload.
- The release keystore is not in this repo and must never be committed.
