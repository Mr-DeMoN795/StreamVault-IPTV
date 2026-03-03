# StreamVault IPTV

Android IPTV application built with Kotlin + Jetpack Compose.

This repository contains:
- `StreamVault IPTV/`: full Android Studio project
- `StreamVault IPTV.zip`: packaged snapshot archive

## Highlights

- Multi-provider IPTV support (Xtream Codes + M3U)
- Live TV, movies, and series browsing
- Media3 ExoPlayer playback pipeline
- Room-based offline data model
- WorkManager background sync
- Google Drive backup/restore

## Tech Stack

- Kotlin
- Jetpack Compose (Material 3)
- Hilt
- Room
- WorkManager
- Retrofit/OkHttp
- Media3 ExoPlayer

## Project Layout

```text
StreamVault IPTV/
  app/
  gradle/
  gradlew
  settings.gradle.kts
```

## Getting Started

1. Open `StreamVault IPTV` in Android Studio.
2. Let Gradle sync complete.
3. Configure Google Cloud OAuth/Drive access (see `StreamVault IPTV/README.md`).
4. Run on device or emulator.

## Build & Test

From `StreamVault IPTV/`:

```bash
./gradlew assembleDebug
./gradlew test
```

On Windows PowerShell:

```powershell
.\gradlew.bat assembleDebug
.\gradlew.bat test
```

## Contributing

See [CONTRIBUTING.md](CONTRIBUTING.md) for workflow and PR expectations.

## Notes

- Large binary archives (like `StreamVault IPTV.zip`) are kept intentionally.
- For binaries over 100 MB, use Git LFS.
