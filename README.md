# Second Brain (Native Android)

An offline-first **Native Android (Kotlin + Jetpack Compose)** personal capture and review app for saving YouTube links, Instagram Reels, screenshots, and notes locally with zero friction.

## Architecture & Key Features

* **Zero-Prompt OS Sharesheet Capture (`ShareReceiverActivity`)**:
  * Translucent `ACTION_SEND` / `ACTION_SEND_MULTIPLE` receiver (`text/*`, `image/*`) that classifies and persists items straight to Room without pulling you out of YouTube or Instagram.
  * Schedules `YouTubeEnrichWorker` (`WorkManager` with `NetworkType.CONNECTED`) to resolve YouTube oEmbed titles reliably, even if shared while offline.
* **Automatic & Manual Screenshot Capture (`ScreenshotSyncManager`, `ScreenshotSyncWorker`)**:
  * Syncs new screenshots from `MediaStore` via `WorkManager` `ContentUriTrigger` and foreground resume, copying images into app-private storage (`filesDir/screenshots/`).
  * Supports Android 14+ Selected Photos Access (`READ_MEDIA_VISUAL_USER_SELECTED`) with in-app re-selection in Settings, and uses Android Photo Picker (`PickVisualMedia`) in Capture with zero storage permissions.
* **Offline-First Storage & Search (`Room` + `FTS4`)**:
  * Local SQLite WAL database (`second-brain.db`) with `items` and `items_fts` (`@Fts4`) virtual table, reactive Kotlin `Flow` queries, and DataStore preferences (`SettingsStore`).
* **Local Brain Q&A & Analytics (`LocalBrainEngine`, `InsightsScreen`)**:
  * Natural-language intent parsing and lexical/recency ranking behind a swappable `BrainEngine` interface, alongside KPI tiles, interactive type breakdown chart, top tags, and clipboard digest export.

## Build & Test

```powershell
# Run JVM unit tests (domain normalizer, classifier, formatters, brain engine)
.\gradlew.bat testDebugUnitTest

# Build debug / R8-minified release APKs
.\gradlew.bat assembleDebug assembleRelease

# Deploy via Android CLI
android run
```
