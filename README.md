# Second Brain

An offline-first **Expo (Android + iOS)** personal capture and review app that lets you save YouTube links, Instagram Reels, screenshots, and notes with minimal friction and query them locally.

## 1. What the App Does

- **Three Capture Paths**
  1. **OS Share Sheet (`expo-share-intent`)**: Share a YouTube link, Instagram Reel, URL, text snippet, or image from another app straight into Second Brain with one tap—no form or confirmation dialog.
  2. **Automatic Foreground Screenshot Sync (`expo-media-library`)**: Imports new screenshots whenever you open or return to the app.
  3. **Manual Capture (`src/app/capture.tsx`)**: Paste from clipboard, type a note, or pick an image from Photos with live type detection.
- **Library (`src/app/(tabs)/index.tsx`)**: Search across titles, tags, notes, and link URLs (screenshot file paths are excluded), filter by type (`Screenshots`, `Reels`, `YouTube`, `Notes`) or `#tag`, preview screenshots full-screen, and open links in native apps.
- **Brain & Report (`src/app/(tabs)/insights.tsx`)**: Ask natural-language questions against your local database (`Recent YouTube saves`, `Top YouTube saves`, `Recent notes`, or keyword queries), inspect KPIs (`Total Saved`, `Saved This Week`, `Top Category`) and category breakdowns, jump straight to filtered Library views by tapping any bar or tag, and copy a formatted summary digest to the clipboard.

---

## 2. Why Expo Go Won't Work

Second Brain uses native capabilities that are **not** bundled in Expo Go:
- An iOS Share Extension target and Android `ACTION_SEND` intent filters (`expo-share-intent`).
- Granular photo-library queries and album access (`expo-media-library`).

Use an **Expo Development Build**:

```bash
npx expo prebuild --clean
npx expo run:android   # or: npx expo run:ios
# or build in the cloud with EAS:
eas build --profile development --platform android
eas build --profile development --platform ios
```

> **Identifier Note:** `app.json` currently uses placeholder IDs (`com.secondbrain.app` for `ios.bundleIdentifier` and `android.package`, plus `group.com.secondbrain.app` for the iOS Share Extension App Group). Replace these with your own reverse-domain identifiers before publishing.

---

## 3. Testing the Share Sheet

After installing the Development Build on a physical device (or emulator with the target apps/browser):

- **YouTube**: Open a video or Short in the YouTube app → **Share** → select **Second Brain**. The item saves immediately as `youtube` with tag `YouTube`, displays `"Auto-saved to Second Brain"`, and enriches the title via YouTube oEmbed when online. Sharing the same link again shows `"Already in your Second Brain"`.
- **Instagram**: Open a Reel or post in Instagram → **Share** → **Share to…** → **Second Brain**. Saved as `reel` with tag `Reels` and normalized URL.
- **Image**: Open Gallery / Photos → pick an image → **Share** → **Second Brain**. The image is copied into app storage and saved as a `screenshot`.

---

## 4. Screenshot Sync Limitations

- **Foreground & Launch Only**: Neither iOS nor Android permits a terminated/killed app to monitor screenshots silently in the background. Second Brain syncs on app launch (once SQLite is ready), when returning to the foreground (`AppState` → `'active'`), on pull-to-refresh or Settings **"Sync now"**, and via a 1.5 s debounced `MediaLibrary.addListener` while the app is active.
- **First-Enable Baseline**: The very first sync records a baseline timestamp (`screenshot_last_sync_at`) and imports **zero** historical screenshots so your library isn't flooded with years of old images.
- **Limited / Partial Photo Access (iOS 14+ & Android 14+)**: If you grant limited access (`accessPrivileges === 'limited'`), Second Brain only sees and syncs screenshots you explicitly allow. Settings displays a notice and (on iOS) a button to open the system photo picker.

---

## 5. Where Data Lives

All data is stored locally on the device (no backend, no accounts, no cloud sync):
- **Database**: `second-brain.db` managed by `expo-sqlite` in WAL mode.
- **Images**: Copied into `Paths.document/screenshots/<uuid>.<ext>` via `expo-file-system`.
- **Deletion**: Deleting a screenshot item also deletes its copied file from `screenshots/`. Uninstalling the app removes the SQLite database and all stored images permanently.

---

## 6. Plugging In an LLM

The Brain Q&A UI depends only on the `BrainEngine` interface (`src/domain/types.ts`) and the `brain` export (`src/services/brainQuery.ts`):

1. Implement `BrainEngine` (for example, `LlmBrainEngine`) using `LocalBrainEngine` to retrieve ranked local items as grounded context and an on-device or API LLM to synthesize `summary`.
2. Swap `export const brain: BrainEngine = new LlmBrainEngine();` in `src/services/brainQuery.ts` without modifying any screen or component code.

---

## 7. Implementation Notes

- **Routes under `src/app/`**: Expo SDK 58's default template and `AGENTS.md` place Expo Router screens under `src/app/` (with `@/*` mapped to `./src/*` in `tsconfig.json`) rather than top-level `app/`. All user-visible routes (`/`, `/insights`, `/capture`, `/settings`) match the spec.
- **`expo-media-library` SDK 58 API**: In Expo SDK 58 (`expo-media-library@58.0.14`), the modern `Asset`, `Album`, and `Query` classes were promoted to the root package export while `getAlbumsAsync` / `getAssetsAsync` moved to `expo-media-library/legacy`. `src/services/screenshotWatcher.ts` uses the current `Asset` / `Album` / `Query` API (`requestPermissionsAsync(false, ['photo'])`, `Album.getSmartAlbums()`, `Album.getAlbumsMetadata()`, and `Query`) while preserving the exact sync behavior, 60 s overlap window, 200-asset cap, and baseline logic.
- **`expo-file-system` Modern API**: `src/services/mediaStore.ts` uses `File`, `Directory`, and `Paths` exclusively without importing `expo-file-system/legacy`.
- **Modal Presentation**: `capture` uses `presentation: 'formSheet'` on iOS and `'modal'` on Android to ensure predictable sizing across Android devices.
- **Review Tracking Removed**: Per user preference, `To Review` / `Reviewed` filtering, card toggles, and unreviewed Q&A/report metrics were removed in favor of **Total Saved**, **Saved This Week**, and **Top Category** metrics and a `"Recent YouTube saves"` quick prompt. (The SQLite `reviewed` column in Migration 1 remains harmlessly with `DEFAULT 0` so existing local databases stay compatible.)
