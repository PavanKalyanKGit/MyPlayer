# My Player

An offline, advertisement-free Android video player starter project.

## Included in this build
- Kotlin, Jetpack Compose and Material 3
- AndroidX Media3 ExoPlayer playback
- Local video discovery through MediaStore
- Android-version-aware media permission request
- Video list with duration and file size
- Playback screen with play/pause, seek, rewind/forward and speed selection
- Dark Midnight Cinema visual theme
- No ads, analytics, advertising SDKs, INTERNET permission, or account requirement

## Build
Open this folder in Android Studio (Ladybug or newer), allow Gradle sync, then choose:
**Build > Build Bundle(s) / APK(s) > Build APK(s)**

Or from a terminal with Android SDK and Gradle installed:
- Windows: `gradlew.bat assembleDebug`
- macOS/Linux: `./gradlew assembleDebug`

APK output:
`app/build/outputs/apk/debug/app-debug.apk`

## Release signing
In Android Studio choose **Build > Generate Signed Bundle / APK > APK**, create or select a keystore, and build the release variant. Keep the keystore and passwords private and backed up. Never share your private keystore.

## Notes
This is a first functional baseline, not a claim that every advanced item in the supplied master specification (PiP, background service, gestures, subtitle delay, vault, tablet/foldable QA, etc.) has been implemented or tested. Codec support depends on Android's available decoders. Test on physical devices before distribution.
