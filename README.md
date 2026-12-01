# SAKINA | سَكِينَة

Arabic and English Islamic life organizer for Android: prayer times with adhan, adhkar, Quran with tafsir, tasks, study, habits and a simple assistant. Free, no ads, works offline, no accounts required.

- Website and download: https://skina.web.app
- Releases (APK): https://github.com/Kaiox1290/sakina-app/releases
- Developed by Yousef Esam

## What is in this repository

This repository holds the complete source of the app as shipped, so nothing is lost if a machine, an account or a release page disappears.

```
app/src/main/kotlin/com/sakina/app/   Kotlin + Jetpack Compose app source
app/src/main/assets/                  Quran, tafsir, adhkar and Nawawi text (JSON)
app/src/main/res/                     fonts, adhan audio, widgets, launcher icons
app/src/test/kotlin/                  unit tests (prayer times, dates, streaks, stats)
backend/admin.html                    owner admin page, as deployed on Firebase Hosting (project sakina-stats-ky)
backend/firestore.rules               Firestore security rules, as deployed
backend/firebase.json                 Firebase Hosting + Firestore config for that project
backend/firestore.indexes.json        Firestore indexes (empty)
store/                                privacy policy and store listing text
NOTICE.md                             credits and third-party licences
LICENSE                               GPL-3.0
```

The optional anonymous stats backend and the owner admin page are included for completeness. The app itself runs fully without them; stats are opt-in and off by default.

## Version

Current source: versionName `1.9`, versionCode `11`.

Each release raises versionCode by one and is signed with the same key. The signing key is not in this repository.

## Build

Requirements: JDK 17, Android SDK platform 34 with build-tools 34.0.0, Gradle 8.x.

1. Create `local.properties` with `sdk.dir=/path/to/android/sdk`.
2. Debug build: `gradle assembleDebug`. Unit tests: `gradle testDebugUnitTest`.
3. Release build: `gradle assembleRelease` needs the maintainer's signing key, which is not included. The build reads `SAKINA_KS` (keystore path) and `SAKINA_KS_PASS` (password) from the environment. Make your own keystore and set those variables to build a signed copy. Your APK will carry a different signing certificate, so Android will not install it over the official release.

## Licence

Code: GPL-3.0 (see LICENSE). Anyone may read, learn from, modify and share it. A published modified version must stay under GPL-3.0 and keep the original credits. Religious content, audio and fonts keep their owners' terms; see NOTICE.md.
