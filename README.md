# Kino — Local Video Player

**KinoAndroid** is an independent native Android video player for videos stored on the phone. It is not based on PrismPlay or any earlier player project.

## Identity
- App name: Kino
- Repository: `Emperor-Akai/KinoAndroid`
- Application ID: `app.kino.player`
- Minimum OS: Android 6.0 (API 23)
- Language/UI: Kotlin + native Android Views
- Playback: AndroidX Media3 ExoPlayer 1.5.1
- Network: no `INTERNET` permission; no streaming, ads, analytics, or account system

## Included
- Local video discovery from Android MediaStore
- Search by video title and folder
- All videos, folders, favorites, and recent views
- Grid/list library layouts
- Thumbnail loading on background workers
- Sort order toggle and library refresh
- Video metadata: duration, size, and containing folder
- Playback using Media3 PlayerView
- Resume from last saved position
- Playback speed presets (0.5×–2×)
- External SRT subtitle selection
- Landscape/portrait toggle and keep-screen-on during playback
- Playback controls lock and audio-noisy handling
- Decoder fallback and readable playback error handling
- Local-only preferences and history
- English and Arabic app labels

## Build locally
Requires JDK 17, Android SDK Platform 35, and Gradle 8.9.

```bash
gradle --no-daemon :app:assembleDebug
```

APK: `app/build/outputs/apk/debug/app-debug.apk`.

## GitHub Actions
Every push to `main` and manual workflow dispatch builds a debug APK and uploads it as the `KinoAndroid-debug-apk` artifact. Open the repository's Actions tab, choose the latest successful run, then download the artifact.

## Android 6 compatibility notes
Android 6 is API 23. Media3's minimum API level is 23. Actual format support still depends on the device's hardware/software decoders and the video's codecs; an `.mkv` or `.mp4` extension alone does not guarantee compatibility. The app asks for `READ_EXTERNAL_STORAGE` on first launch. Grant it so MediaStore can list local videos.

## Known validation boundary
The project is configured for Android 6+, but a successful CI build is not the same as a real-device test. Playback, subtitle rendering, storage permission behavior, and performance must still be checked on the OPPO F3 itself. No claim of OPPO F3 hardware testing is made until that test is performed.
