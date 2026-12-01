# My Player — Every Frame. Every Moment.

Ad-free local video player for Android (Kotlin, Jetpack Compose, Material 3, Media3 ExoPlayer).
Package: `com.movora.player`. No INTERNET permission, no ad SDKs, no trackers.

## Build
- **GitHub Actions:** push to `main` → Actions tab → latest run → download artifact `MyPlayer-debug-apk`.
- **Android Studio:** open this folder, let Gradle sync, Build > Build APK(s).
- **Command line:** `gradle assembleDebug` (Gradle 8.7, JDK 17) → `app/build/outputs/apk/debug/app-debug.apk`

## Features
Library (MediaStore), folders, history + resume, favorites, hide, share, delete (system confirmation),
search, sort, grid/list, thumbnails (cached), full-screen player with gesture controls
(double-tap skip, swipe seek/brightness/volume, pinch zoom, long-press 2x), speed 0.25x–4x,
aspect modes, audio/subtitle track selection, external subtitles (SRT/VTT/SSA/ASS), sleep timer,
screen lock, rotation lock, Picture-in-Picture, "Open with" support, light/dark/system theme,
8 accent colours + custom colour picker, 4 grey palettes, AMOLED black, dynamic colour (Android 12+), adaptive layouts (bottom bar on phones, rail on tablets).

## Not implemented yet
Background audio service/notification, audio-only mode, subtitle/audio delay, biometric lock for hidden videos,
Room/DataStore (uses SharedPreferences for now).

## Signed release
Create a keystore in Android Studio (Build > Generate Signed Bundle / APK) or via `keytool`,
then sign the output of `gradle assembleRelease`.
