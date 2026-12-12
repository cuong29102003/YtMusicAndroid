# YtMusicAndroid

Android YouTube Music client built with Kotlin, Jetpack Compose, ExoPlayer, and Media3.

## Features
- WebView-based YouTube Music player (music.youtube.com)
- Background playback with MediaSession/Notification
- Download support (WorkManager)
- Material3 UI with dark/light theme
- Local database (Room) for library/downloads/settings

## Build Requirements
- Java 17+
- Android SDK (API 34)
- Gradle 8.5+

## Local Build
```bash
# Linux/macOS
./gradlew assembleDebug

# Windows
gradlew.bat assembleDebug
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

## GitHub Actions Build
Push to main branch or trigger workflow manually. APK artifact will be available in Actions tab.

## Project Structure
```
app/
├── src/main/
│   ├── java/com/ytmusic/
│   │   ├── data/           # Repository, API, Database
│   │   ├── di/             # Hilt modules
│   │   ├── player/         # ExoPlayer, MediaSession, Download
│   │   ├── ui/             # Compose screens (Home, Player, Settings)
│   │   ├── MainApplication.kt
│   │   └── MainActivity.kt
│   ├── res/
│   └── AndroidManifest.xml
├── build.gradle.kts
└── proguard-rules.pro
```

## Architecture
- **MVVM** with Hilt DI
- **Repository** pattern with Room + Retrofit
- **Media3 Session** for background playback
- **ExoPlayer** for audio streaming
- **WorkManager** for downloads

## Limitations (vs ytm-rs desktop)
This is a WebView wrapper - it loads music.youtube.com in a WebView. Native features like:
- ✅ Background playback
- ✅ Media notifications
- ✅ Downloads
- ✅ Basic equalizer (planned)
- ❌ Lyrics (requires API)
- ❌ SponsorBlock
- ❌ AirPlay/Chromecast (use Cast SDK)
- ❌ Karaoke/vocal separation
- ❌ Shazam recognition

For full native features, consider forking [ViMusic](https://github.com/vfsfitvnm/ViMusic) or [NewPipe](https://github.com/TeamNewPipe/NewPipe).