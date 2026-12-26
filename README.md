# LinkPad

LinkPad is a native Android visual link-notepad built with Jetpack Compose, Material 3, Room, Coil, OkHttp, and Jsoup. Share links from Instagram, YouTube, Discord, Twitch, X, Reddit, browsers, or any other app directly through the Android System Share Sheet and save them as rich notepad cards with thumbnails, platform badges, exact timestamps, and personal notes.

## Features

- **System Share Sheet Integration** — Translucent overlay (`ShareReceiverActivity` + `ModalBottomSheet`) appears over the source app on `ACTION_SEND` (`text/plain`), extracts the first valid URL from noisy shared text, fetches a preview thumbnail with a loading shimmer, lets you edit the title and add a note, and returns you right back to the app you shared from.
- **3-Tier Metadata Extraction** (`MetadataFetcher`, 6-second timeout on `Dispatchers.IO`):
  1. **YouTube Fast Path:** Detects standard, Shorts, `youtu.be`, embed, and live video IDs and queries YouTube oEmbed (`https://www.youtube.com/oembed?format=json`) with a deterministic `hqdefault.jpg` thumbnail fallback.
  2. **Open Graph Scraping:** Uses OkHttp + Jsoup with a mobile User-Agent to parse `og:image`, `twitter:image`, `og:title`, and `<title>`, resolving relative image URLs against the final page URL.
  3. **Graceful Fallback:** Never fails saving when platforms block scraping — generates a clean fallback title (e.g., `Instagram Reel`, `Discord Invite`, or host domain) and renders a stylized branded placeholder card.
- **Platform Detection & Badges** — Automatically detects Instagram, YouTube, Discord, Twitch, X (Twitter), Reddit, and general Web links, each with distinct accent colors and icons.
- **Visual Notepad Feed**:
  - Toggle between **List view** and **2-column Grid view**.
  - Pinned links stay at the top, followed by newest first.
  - Real-time search across titles, notes, and URLs.
  - Scrollable platform filter chips (`All`, `Instagram`, `YouTube`, `Discord`, `Twitch`, `Other`).
  - Card quick actions: **Open Link**, **Copy URL**, **Pin/Unpin**, **Edit Note**, **Retry Metadata Fetch**, and **Delete** (with Undo snackbar).
  - Manual **Add Link** FAB (`+`) for pasting URLs directly inside the app.
- **Light & Dark Theme Support** — Clean Material 3 theme adapted for both light and dark modes with edge-to-edge layout.

## Architecture & Project Structure

```text
app/src/main/java/com/example/linkpad/
├── LinkPadApplication.kt          # Lazy wiring for DB, MetadataFetcher, Repository
├── MainActivity.kt                # Main host activity (edge-to-edge)
├── data/
│   ├── LinkNoteRepository.kt      # Single source of truth coordinating Room & fetcher
│   ├── local/
│   │   ├── LinkNoteEntity.kt      # Room entity (url, title, note, thumbnail, platform, createdAt, isPinned)
│   │   ├── LinkNoteDao.kt         # Reactive Flow queries & CRUD operations
│   │   └── LinkPadDatabase.kt     # Room database singleton
│   └── metadata/
│       ├── Platform.kt            # Platform & PlatformFilter enums with accent palettes
│       ├── PlatformDetector.kt    # Domain-to-platform mapping & fallback titles
│       ├── UrlExtractor.kt        # Regex URL extractor & input normalizer
│       └── MetadataFetcher.kt     # 3-tier OkHttp + Jsoup + YouTube oEmbed fetcher
├── ui/
│   ├── components/
│   │   ├── PlatformVisuals.kt     # Badges, gradients, Coil thumbnail, shimmer loader
│   │   ├── LinkNoteCard.kt        # List & Grid notepad cards with quick actions
│   │   └── LinkDialogs.kt         # EditNoteDialog & AddLinkDialog
│   ├── main/
│   │   ├── MainViewModel.kt       # StateFlow state, filtering, CRUD & retry handling
│   │   └── LinkPadMainScreen.kt   # Search, filter chips, list/grid feed, empty states
│   ├── share/
│   │   ├── ShareReceiverActivity.kt # Translucent ACTION_SEND overlay activity
│   │   └── ShareBottomSheet.kt    # ModalBottomSheet preview & note editor
│   └── theme/                     # Material 3 light/dark colors & typography
└── util/
    └── DateTimeFormatter.kt       # Thread-safe date/time formatting (e.g., Dec 26, 2026 • 1:45 PM)
```

## Tech Stack

- **UI:** Jetpack Compose, Material 3, Material Icons Extended
- **Persistence:** Room (`2.8.5`) via KSP (`2.3.16`)
- **Images:** Coil Compose (`2.7.0`)
- **Networking & Parsing:** OkHttp (`5.5.1`), Jsoup (`1.24.1`)
- **Async & Lifecycle:** Kotlin Coroutines (`1.11.0`), Lifecycle ViewModel Compose (`2.11.1`)
- **SDK:** `minSdk = 24`, `compileSdk = 37`, `targetSdk = 37`, AGP `9.5.3`, Kotlin `2.2.10`

## Build & Install

### Android Studio
1. Open the `LinkPad` folder in Android Studio.
2. Let Gradle sync finish.
3. Select an Android device or emulator (API 24+) and click **Run**.

### Command Line
```bash
# Build debug APK
./gradlew assembleDebug

# Install directly to a connected device/emulator
./gradlew installDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.
