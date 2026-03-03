# StreamVault IPTV

An Android IPTV application built with Kotlin and Jetpack Compose that supports M3U playlists and Google Drive backup/restore functionality.

## Features

- **Multi-service IPTV**: Add multiple providers (Xtream Codes, M3U) and switch instantly
- **Live + VOD + Series**: Browse categories, play live channels, movies, and episodes
- **Auto Sync**: WorkManager background refresh with Room as the source of truth
- **Fast Search + Paging**: Scales to large IPTV datasets without UI jank
- **Media Playback**: Media3 ExoPlayer with retry, buffering, and custom headers
- **Google Drive Backup**: Backup and restore app data to Google Drive
- **Modern UI**: Material Design 3 with Jetpack Compose

## Architecture

- **Hilt**: Dependency injection
- **Room**: Source of truth for services, categories, media items, stream sources, EPG
- **WorkManager**: Periodic and one-off sync jobs
- **Provider plugins**: Provider-agnostic interface for services
- **Repository layer**: DB-first reads + background refresh
- **Paging + Flow**: Fast lists and reactive UI updates
- **Media3 ExoPlayer**: Single PlayerController instance shared by UI

## Google Cloud Setup

To enable Google Sign-In and Drive API access, you need to configure your Google Cloud project:

### Prerequisites

1. **Google Cloud Project**: Create or use project ID: `streamvaultiptv`
2. **Package Name**: Must be exactly `com.demon.streamvault`
3. **OAuth Client**: Create an Android OAuth 2.0 client named "Android client 1"

### Setup Checklist

#### 1. Create/Select Google Cloud Project
- Go to [Google Cloud Console](https://console.cloud.google.com/)
- Create a new project or select existing project with ID: `streamvaultiptv`
- Enable Google Drive API for the project

#### 2. Configure OAuth Consent Screen
- Navigate to **APIs & Services** > **OAuth consent screen**
- Choose **External** (for testing) or **Internal** (for organization)
- Fill in required fields:
  - App name: StreamVault IPTV
  - User support email: Your email
  - Developer contact: Your email
- Add scope: `https://www.googleapis.com/auth/drive.file`
- Add test users (if in Testing mode)

#### 3. Create OAuth 2.0 Client ID
- Navigate to **APIs & Services** > **Credentials**
- Click **Create Credentials** > **OAuth client ID**
- Select **Android** as application type
- Name: `Android client 1`
- Package name: `com.demon.streamvault` (must match exactly)
- SHA-1 certificate fingerprint: Get from your debug keystore

#### 4. Get SHA-1 Fingerprint

**For Debug Build:**
```bash
# On Windows (PowerShell)
keytool -list -v -keystore "%USERPROFILE%\.android\debug.keystore" -alias androiddebugkey -storepass android -keypass android

# On macOS/Linux
keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android
```

**For Release Build:**
```bash
keytool -list -v -keystore your-release-key.keystore -alias your-key-alias
```

Copy the SHA-1 fingerprint (format: `XX:XX:XX:...`) and paste it in the OAuth client configuration.

#### 5. Download google-services.json (Optional)
- If using Firebase, download `google-services.json` and place it in `app/` directory
- Note: This app uses Google Sign-In directly, so this step is optional

#### 6. Verify Configuration
- Package name: `com.demon.streamvault` (OK)
- OAuth client name: `Android client 1` (OK)
- SHA-1 fingerprint matches your keystore (OK)
- Drive API scope: `https://www.googleapis.com/auth/drive.file` (OK)
- Test users added (if in Testing mode) (OK)

### Testing Mode vs Production

**Testing Mode:**
- Only test users added in OAuth consent screen can sign in
- Add your Google account email as a test user
- Suitable for development and testing

**Production:**
- Any Google account can sign in
- Requires app verification if using sensitive scopes
- Suitable for public release

## Build Instructions

1. Clone the repository
2. Open in Android Studio
3. Sync Gradle files
4. Ensure Google Cloud setup is complete (see above)
5. Build and run on device or emulator

## Project Structure

```
app/src/main/java/com/demon/streamvault/
|-- data/
|   |-- api/           # API models + helpers
|   |-- backup/        # Backup/restore ZIP manager
|   |-- database/      # Room database + migrations
|   |-- dao/           # Room DAOs
|   |-- model/         # Room entities
|   |-- provider/      # Provider plugin interface + implementations
|   |-- repository/    # Repository layer
|   |-- sync/          # WorkManager sync
|   `-- drive/         # Google Drive API client
|-- di/                # Hilt modules
|-- player/            # Media3 PlayerController
|-- ui/
|   |-- components/    # Compose components
|   |-- navigation/    # Navigation graph
|   |-- screen/        # Screens
|   |-- theme/         # Material3 theme
|   `-- viewmodel/     # ViewModels
|-- MainActivity.kt    # Main entry point
```

## Backup Format

Backups are stored as ZIP files with the following structure:
- `meta.json`: Version and timestamp information
- `settings.json`: DataStore preferences export
- `db.sqlite`: Room database export

Backup naming: `streamvault_backup_YYYY-MM-DD_HH-mm.zip`

The app keeps the latest 10 backups automatically.

## Testing

Run unit tests:
```bash
./gradlew test
```

Run instrumented tests:
```bash
./gradlew connectedAndroidTest
```

## License

This project is provided as-is for educational purposes.

## Troubleshooting

### Google Sign-In Issues
- Verify package name matches exactly: `com.demon.streamvault`
- Check SHA-1 fingerprint matches your keystore
- Ensure test users are added if in Testing mode
- Verify Drive API is enabled in Google Cloud Console

### Backup/Restore Issues
- Ensure you're signed in to Google
- Check internet connection
- Verify Drive API permissions are granted
- Check app logs for detailed error messages

## StreamVault Internal Notes

### Adding a Provider
- Implement `Provider` in `app/src/main/java/com/demon/streamvault/data/provider/`.
- Register the provider in `app/src/main/java/com/demon/streamvault/di/ProviderModule.kt`.
- Create a `ServiceAccount` via `IptvViewModel.addXtreamService` or `IptvViewModel.addM3uService`.

### Sync Flow
- `ProviderSyncWorker` runs periodic/one-time sync via `SyncScheduler`.
- The worker calls `MediaRepository.syncService` which writes categories, media items, and stream sources.
- Sync status is stored in `ServiceAccount.lastSync/lastError` and `SyncDiagnosticsStore`.

### DB Entities
- Room entities live in `app/src/main/java/com/demon/streamvault/data/model/`.
- Core tables: `ServiceAccount`, `Category`, `MediaItemEntity`, `StreamSource`, `EpgProgram`.
- Favorites/History live in `FavoriteEntity` and `WatchHistoryEntity`.

### Player Control
- `PlayerController` is a singleton owner of the Media3 ExoPlayer instance.
- `PlayerScreen` pulls `StreamSource` entries and calls `PlayerController.setPlaylist`.
- Playback state and retries are handled inside `PlayerController`.


