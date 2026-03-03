# StreamVault IPTV

Android IPTV application built with Kotlin + Jetpack Compose.

This repository contains the full Android Studio project at repository root.

## Screenshot

![StreamVault Home Screen](docs/images/home-screen.png)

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
app/
gradle/
gradlew
settings.gradle.kts
```

## Getting Started

1. Open this repository in Android Studio.
2. Let Gradle sync complete.
3. Configure Google Cloud OAuth/Drive access (see app docs/config files).
4. Run on device or emulator.

## Build & Test

From repository root:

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

- Large binary archives should be published as GitHub Release assets.
- For binaries over 100 MB, use Git LFS.
