# Build Instructions for YtMusicAndroid

## Prerequisites
- **Java 17** (JDK 17+)
- **Android SDK** (API 34, Build Tools 34.0.0)
- **Gradle 8.5+** (included via wrapper)

## Local Build (Linux/macOS/Windows with JDK)

```bash
# 1. Install Java 17
# Ubuntu/Debian:
sudo apt install openjdk-17-jdk

# macOS:
brew install openjdk@17

# Windows: Download from https://adoptium.net/temurin/releases/

# 2. Install Android SDK
# Option A: Android Studio (includes SDK)
# Option B: Command line tools
# https://developer.android.com/studio#command-tools

# 3. Set environment variables
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk  # Adjust path
export ANDROID_HOME=$HOME/Android/Sdk
export PATH=$PATH:$ANDROID_HOME/cmdline-tools/latest/bin:$ANDROID_HOME/platform-tools

# 4. Accept licenses
yes | sdkmanager --licenses

# 5. Build
cd C:/YtMusicAndroid
./gradlew assembleDebug

# Output: app/build/outputs/apk/debug/app-debug.apk
```

## GitHub Actions Build (Recommended - No Local Setup)

1. **Push to GitHub:**
```bash
cd C:/YtMusicAndroid
git init
git add .
git commit -m "Initial commit: Full native YouTube Music Android client"
git branch -M main
git remote add origin https://github.com/YOUR_USERNAME/YtMusicAndroid.git
git push -u origin main
```

2. **Enable GitHub Actions:**
   - Go to repository Settings → Actions → General
   - Enable "Allow all actions and reusable workflows"

3. **Trigger Build:**
   - Go to Actions tab → "Build APK" workflow → "Run workflow"
   - Or push a commit to main branch

4. **Download APK:**
   - Wait for build to complete (~5-10 minutes)
   - Click "Artifacts" → Download `YtMusicAndroid-debug.zip`
   - Extract to get `app-debug.apk`

## Project Structure

```
YtMusicAndroid/
├── app/
│   ├── src/main/java/com/ytmusic/
│   │   ├── core/                    # Core engine (native features)
│   │   │   ├── api/                 # Innertube API client
│   │   │   ├── crypto/              # Signature decryption (nsig, throttling)
│   │   │   ├── stream/              # Stream extraction + ExoPlayer MediaSource
│   │   │   ├── parser/              # Browse/Search response parsing
│   │   │   ├── lyrics/              # Lyrics parsing (LRC + synced)
│   │   │   ├── download/            # Download manager + metadata embedding
│   │   │   └── equalizer/           # 10-band equalizer with presets
│   │   ├── data/
│   │   │   ├── local/               # Room database (library, downloads, settings)
│   │   │   └── repository/          # Main repository coordinating all features
│   │   ├── di/                      # Hilt dependency injection modules
│   │   ├── player/                  # ExoPlayer + MediaSession + MediaController
│   │   └── ui/                      # Compose UI screens
│   │       ├── home/                # Home feed (WebView YouTube Music)
│   │       ├── library/             # Library (Songs, Albums, Artists, Playlists)
│   │       ├── search/              # Search with recent queries
│   │       ├── downloads/           # Download management
│   │       ├── settings/            # Settings + Equalizer UI
│   │       ├── player/              # Full-screen player + Lyrics + Queue
│   │       ├── navigation/          # Navigation graph
│   │       └── theme/               # Material3 theming
│   └── build.gradle.kts
├── .github/workflows/build.yml      # GitHub Actions CI
├── gradlew / gradlew.bat
├── settings.gradle.kts
└── README.md
```

## Features Implemented

| Feature | Status | Implementation |
|---------|--------|----------------|
| **Innertube API** | ✅ | Full browse, search, next, player, playlist, library, artist, album, lyrics |
| **Signature Decryption** | ✅ | nsig, throttling, signatureCipher decryption (ported from ytm-rs) |
| **Stream Extraction** | ✅ | HLS, DASH, progressive formats with quality selection |
| **Audio Player** | ✅ | ExoPlayer + MediaSession + background playback + notifications |
| **Lyrics** | ✅ | Synced (LRC) + static lyrics + translations |
| **Downloads** | ✅ | Foreground service + WorkManager + ID3 metadata + artwork |
| **Equalizer** | ✅ | 10-band + 12 presets + custom bands |
| **Library** | ✅ | Songs, Albums, Artists, Playlists, Subscriptions |
| **Search** | ✅ | Real-time search with recent queries |
| **Queue Management** | ✅ | Play next, add to queue, reorder, shuffle, repeat |
| **Background Playback** | ✅ | MediaSessionService + MediaController |
| **Room Database** | ✅ | Local storage for library, downloads, settings |

## Architecture

```
┌─────────────────────────────────────────────────────┐
│                    UI Layer (Compose)               │
│  Home | Library | Search | Downloads | Settings    │
└─────────────────────┬───────────────────────────────┘
                      │
┌─────────────────────▼───────────────────────────────┐
│              MediaController (ViewModel)            │
│  Playback state | Queue | Lyrics | Downloads        │
└─────────────────────┬───────────────────────────────┘
                      │
┌─────────────────────▼───────────────────────────────┐
│              YtMusicRepository                      │
│  Coordinates: API, Stream, Download, Lyrics, EQ    │
└─────────────────────┬───────────────────────────────┘
                      │
        ┌─────────────┼─────────────┐
        ▼             ▼             ▼
┌─────────────┐ ┌─────────────┐ ┌─────────────┐
│ InnertubeApi│ │StreamExtract│ │DownloadMgr  │
│  (API)      │ │    (ExoPlayer)│ │ (WorkMgr)   │
└─────────────┘ └─────────────┘ └─────────────┘
        │             │
        ▼             ▼
┌─────────────┐ ┌─────────────┐
│SignatureDecr│ │  Parser     │
│  (nsig)     │ │ (Browse)    │
└─────────────┘ └─────────────┘
```

## Differences from ytm-rs Desktop

| Feature | ytm-rs Desktop | YtMusicAndroid |
|---------|----------------|----------------|
| UI Framework | egui (Rust) | Jetpack Compose (Kotlin) |
| WebView | wry (WebView2/WebKit) | Android WebView (for web fallback) |
| Player | rodio + custom | ExoPlayer (native Android) |
| Background | System tray | MediaSessionService + Notification |
| Downloads | Custom thread pool | WorkManager + Foreground Service |
| Equalizer | rubato (Rust) | Android AudioEffect.Equalizer |
| Lyrics | Custom parser | LRC + synced parser |
| SponsorBlock | ✅ | ⚠️ Planned |
| AirPlay/Chromecast | ✅ | ⚠️ Planned (Cast SDK) |
| Karaoke/Vocal Sep | ✅ (ONNX) | ⚠️ Planned (Tract mobile) |
| Shazam Recognition | ✅ | ⚠️ Planned |

## Next Steps for Full Parity

1. **SponsorBlock** - Add API integration in `StreamExtractor`
2. **Chromecast** - Implement Cast SDK in `player/cast/`
3. **AirPlay** - Implement AirPlay 2 in `player/airplay/`
4. **Karaoke** - Port ONNX vocal separation to Tract mobile
5. **Recognition** - Add ShazamKit or custom fingerprinting
6. **Native Web Player** - Replace WebView with full Innertube UI parsing

## License

GPL-3.0-only (same as ytm-rs)