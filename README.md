# LinkPad

LinkPad is a native Android visual link-notepad built with Jetpack Compose, Material 3, Room, Coil 3, OkHttp, Jsoup, WorkManager, BiometricPrompt, DataStore, Navigation Compose, and Kotlinx Serialization. Share links from Instagram, YouTube, Discord, Twitch, TikTok, X, Reddit, browsers, or any other app and keep them permanently with local cached thumbnails, timestamps, notes, collections, reminders, and a biometrically locked Hidden Vault.

## Features

### Deep Android Sharing
- **Translucent Share Sheet Overlay** (`ShareReceiverActivity` + `ModalBottomSheet`) — Pops over the source app on `ACTION_SEND` (`text/plain`), extracts the first clean URL, shimmers while fetching a preview, lets you edit the title, pick a collection, add a quick note, toggle **Hide in Vault**, and confirms with a haptic pulse + animated checkmark before returning to the app you shared from.
- **Direct Share Shortcuts** (`shortcuts.xml` + `ShortcutManagerCompat`):
  - **Save to LinkPad** (saves to your main feed)
  - **Save to Hidden Vault** (pre-toggles Vault mode in the share sheet)
- **Quick Settings Tile** (`ClipboardSaveTileService`) — Copy any link (e.g., from Instagram's bottom bar), pull down Quick Settings, tap **Save Link**, and LinkPad opens its translucent share sheet pre-filled from your clipboard.

### Permanent Local Thumbnails & 3-Tier Metadata
- **3-Tier `MetadataFetcher`** (`Dispatchers.IO`, 6-second timeout):
  1. **YouTube Fast Path:** Detects watch/Shorts/`youtu.be`/embed/live IDs and queries YouTube oEmbed with `hqdefault.jpg` fallback.
  2. **Open Graph & Twitter Cards:** Scrapes `og:image`, `twitter:image`, `og:title`, and `<title>` via OkHttp + Jsoup with a mobile User-Agent and relative URL resolution.
  3. **Graceful Fallback:** Never blocks saving on login walls — generates a clean platform/domain title and renders a stylized gradient card.
- **`LocalThumbnailStore`**: Saves downloaded images to `filesDir/thumbs/` (main) or `filesDir/vault_thumbs/` (hidden), creating `.nomedia` files in both directories so thumbnails never pollute Google Photos/Gallery. Moves files automatically when hiding/unhiding and deletes them when a note is permanently removed.

### Hidden Vault & Privacy
- **Biometric + 4-Digit PIN Fallback:** Uses `BiometricPrompt` (Fingerprint / Face) with a custom 4-digit PIN keypad stored as a **salted SHA-256 hash** in DataStore Preferences.
- **Screen Protection:** Automatically applies `WindowManager.LayoutParams.FLAG_SECURE` whenever viewing the Hidden Vault or any hidden link detail screen (blocks screenshots and Recents previews), clearing it upon exit.
- **Auto-Lock:** Locks immediately when the app moves to the background (`ON_STOP`).
- **Stealth Mode:** Toggleable in Settings to hide the Vault lock icon from the top bar; unlock by **long-pressing the "LinkPad" title** (with haptic pulse).
- **Single & Batch Transfers:** Swipe left on any card (animated lock reveal), use the card overflow menu, or long-press to enter multi-select mode and move links between Main and Hidden Vault.

### Collections, Reminders & Backup
- **Collections:** Pre-populated with `Watch Later`, `Inspiration`, `Coding`, and `Reads` (Room v2 with `MIGRATION_1_2` preserving existing v1 data).
- **Revisit Later Reminders:** Backed by `WorkManager` with quick presets (`Tonight • 8:00 PM`, `Tomorrow • 9:00 AM`) and a custom Material 3 Date & Time picker. Requests `POST_NOTIFICATIONS` at runtime on Android 13+ only when setting a reminder.
- **JSON Backup & Restore:** Export and import links, notes, and collections via Storage Access Framework (`CreateDocument` / `OpenDocument`). Including Hidden Vault links in an export requires biometric verification.

### 120Hz Motion & Design
- **`SharedTransitionLayout`** morphs thumbnail and title smoothly between Main/Vault cards and `LinkDetailScreen`.
- **`Modifier.animateItem`** with spring physics on `LazyColumn` and 2-column `LazyVerticalStaggeredGrid`.
- **Press-scale spring feedback**, **swipe-to-hide / swipe-to-pin** with haptics, **shimmer placeholders**, **crossfade layout toggle**, and **animated lock morph**.
- **Material 3 Dynamic Color** (Android 12+, toggleable) with a dark-first OLED fallback palette (`#0B0D12`).

## Pinning LinkPad in Android's Share Sheet
1. Share any link from Chrome, YouTube, Instagram, etc.
2. Scroll to **LinkPad** (or its Direct Share shortcuts **Save to LinkPad** / **Save to Hidden Vault**).
3. Long-press the icon and tap **Pin** so it always appears at the top row.
4. *(Optional)* Swipe down twice on the notification shade, tap the edit pencil, and drag **Save Link** into your Quick Settings tiles.

## Setting Up Hidden Vault
1. Tap the **Lock** icon in the top bar (or long-press the **LinkPad** title if Stealth Mode is enabled).
2. Create and confirm a **4-digit PIN**.
3. On subsequent visits, use Fingerprint/Face unlock or tap your 4-digit PIN.
4. To enable **Stealth Mode**, go to **Settings → Hidden Vault & Privacy → Stealth Mode**.

## Architecture

```text
app/src/main/java/com/example/linkpad/
├── LinkPadApplication.kt           # Wires DB, thumbnail store, prefs, WorkManager, shortcuts
├── MainActivity.kt                 # FragmentActivity hosting LinkPadNavHost & reminder deep links
├── data/
│   ├── LinkNoteRepository.kt       # Coordinates Room, MetadataFetcher, thumbnails & reminders
│   ├── backup/BackupManager.kt     # kotlinx.serialization JSON export/import via SAF
│   ├── local/                      # Room v2 (LinkNoteEntity, CollectionEntity, DAOs, migration) & LocalThumbnailStore
│   ├── metadata/                   # Platform, PlatformDetector, UrlExtractor, 3-tier MetadataFetcher
│   ├── preferences/                # VaultPreferences (DataStore)
│   └── security/PinHasher.kt       # Salted SHA-256 PIN hashing & constant-time verification
├── tile/ClipboardSaveTileService.kt # Quick Settings Tile for clipboard saving
├── worker/                         # NotificationHelper, ReminderWorker, ReminderScheduler
└── ui/
    ├── components/                 # PlatformVisuals (Coil 3), LinkNoteCard (swipe/press/shared), Dialogs
    ├── detail/LinkDetailScreen.kt  # Rich editor with shared elements, collections & reminders
    ├── main/                       # MainViewModel & LinkPadMainScreen (staggered grid / list / batch bar)
    ├── navigation/LinkPadNavHost.kt # SharedTransitionLayout + Navigation Compose
    ├── settings/SettingsScreen.kt  # Stealth Mode, Dynamic Color, PIN & SAF backup/restore
    ├── share/                      # DirectShareShortcuts, ShareReceiverActivity, ShareBottomSheet
    ├── vault/                      # PinComponents & HiddenVaultScreen (FLAG_SECURE + auto-lock)
    └── theme/                      # OLED dark-first Material 3 palette & typography
```

## Build & Test

```bash
# Build debug APK
./gradlew assembleDebug

# Run unit tests (UrlExtractor, PlatformDetector, PinHasher)
./gradlew testDebugUnitTest

# Install directly to a connected device/emulator
./gradlew installDebug
```

Debug APK output: `app/build/outputs/apk/debug/app-debug.apk`.
