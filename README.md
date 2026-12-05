# SkyPlus Shopping

Shared shopping list for a household — husband and wife work on the same list, in the
supermarket, one tap per item. Offline first: everything is written to the phone's
database and stays usable without internet.

- applicationId: `com.skyplus.shopping` (permanent — do not change)
- versionCode 2 · versionName 1.1.0
- minSdk 24 · targetSdk 35 · Kotlin 2.0 + Jetpack Compose (Material 3) + Room + DataStore

## What version 1.1 has

- Household list: a member name and a 6-character household code; both phones use the same code
- Checklist mode: filters All / To Buy / In Cart, one-tap check, clear checked
- Item detail: name, quantity, unit (pcs, kg, g, l, ml, pack, dozen), category, note, price estimate
- Who did what: every row shows who added it and who checked it
- Quick add: one-tap chips built from names already used
- Search, sort by added order / name / category
- Budget: spent, remaining, planned, progress bar and an over-budget warning
- Spend summary per category
- Voice quick entry (Android speech recogniser, Tamil `ta-IN`) and share the list as text
- SKYPLUS design system: indigo `#1E3A8A`, teal `#0D9488`, yellow `#FACC15` accent only, Poppins type scale

## Not in this version

- Real-time sync between the two phones. The seam is `data/SyncConfig.kt`: set
  `APPSYNC_ENDPOINT` once the AWS AppSync + DynamoDB backend exists. Until then every
  row is stored with `isSynced = false`, ready to be pushed.
- Nearby supermarkets, maps, travel time and shopping-time estimate — Phase 2, needs a
  Google Maps API key.
- Google Sign-In, Play Store release (signed AAB).

## Build

CI provisions Gradle 8.9 itself, so no wrapper jar is committed:

```
gradle :app:assembleDebug
```

`.github/workflows/build-apk.yml` builds the debug APK on every push to `main` and
uploads it as the artifact `skyplus-shopping-debug-apk`.

## Database

Room schema version 2. Version 1 shipped only as an internal test build, so the app
uses `fallbackToDestructiveMigration()` once. From version 3 onwards every schema
change needs a written migration and a test.

## Release rules

- `versionCode` increases by 1 for every Play Store upload.
- The release keystore is never committed; `.gitignore` blocks `*.jks` / `*.keystore`.
