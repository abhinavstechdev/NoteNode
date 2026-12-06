# NoteNode

**CAPTURE • ORGANIZE • REMEMBER**

NoteNode is an offline-first, privacy-focused Android notes application built with Kotlin and Jetpack Compose, styled around a **Nothing OS minimalist monochrome** visual language with `#E31B23` red accents. It combines fast distraction-free note capture with AES-256-GCM encrypted locked notes, vector-backed editable drawings, voice memos, reminders, local backups, and home screen widgets—with zero cloud accounts or tracking.

![Kotlin](https://img.shields.io/badge/Kotlin-2.x-7F52FF?style=flat-square&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white)
![Min SDK](https://img.shields.io/badge/Min%20SDK-24-000000?style=flat-square&logo=android&logoColor=white)
![Target SDK](https://img.shields.io/badge/Target%20SDK-36-E31B23?style=flat-square&logo=android&logoColor=white)
![Offline First](https://img.shields.io/badge/Storage-100%25%20Offline--First-151515?style=flat-square)

---

## Table of Contents

- [Design Language](#design-language)
- [Features](#features)
  - [Notes & Organization](#notes--organization)
  - [Rich & Markdown Editor](#rich--markdown-editor)
  - [Drawing Canvas & Image Viewer](#drawing-canvas--image-viewer)
  - [Voice Notes & Media Attachments](#voice-notes--media-attachments)
  - [Privacy & Vault Security](#privacy--vault-security)
  - [Reminders & Home Screen Widgets](#reminders--home-screen-widgets)
  - [Backup, Export & Import](#backup-export--import)
- [Tech Stack](#tech-stack)
- [Architecture & Project Structure](#architecture--project-structure)
- [Permissions](#permissions)
- [Getting Started](#getting-started)
- [Running Tests](#running-tests)

---

## Design Language

NoteNode uses a high-contrast monochrome palette with restrained `#E31B23` red accents for active states, pins, completed checkboxes, and primary actions:

| Token | Value | Usage |
| :--- | :--- | :--- |
| Primary Background | `#000000` | Pure AMOLED canvas |
| Secondary / Card Surface | `#0D0D0D` | Note cards, panels |
| Elevated Surface | `#151515` | Toolbars, dialogs, chips |
| Subtle Border | `#242424` | Hairline 1dp outlines |
| Primary Text | `#FFFFFF` | Titles & primary body |
| Secondary / Muted Text | `#A0A0A0` / `#666666` | Previews, timestamps, inactive states |
| Primary Accent | `#E31B23` | Active filters, pins, FAB, primary CTAs |

- **Typography:** Local bundled fonts (`Doto` dot-matrix for screen headings like `NOTES.`, `Inter` for clean long-form reading, and `JetBrains Mono` for timestamps, tags, and uppercase metadata).
- **Adaptive Layout:** Switches cleanly between compact handheld layouts (bottom navigation bar, 2-column staggered masonry grid or single-column list) and wide/tablet screens (`NavigationRail`, 3-column masonry grid).

---

## Features

### Notes & Organization
- **Home Feed:** Dedicated **Pinned** section paired with a responsive masonry grid or list view (`NotesHomeScreen`).
- **Quick Filters:** Instant filtering across `ALL`, `PINNED`, `TAGS`, `ARCHIVE`, `CHECKLISTS`, `LOCKED`, and `REMINDERS`.
- **Multi-Select Batch Actions:** Long-press cards to pin/unpin, move to folder, add tags, lock/unlock, duplicate, archive, share, export, or move to trash.
- **Folders & Subfolders:** Hierarchical folders with custom icons, pinning, reordering, folder-level locking, and folder Markdown export.
- **Tag Manager:** Create, rename, delete, and merge `#tags` with live note counts.
- **Powerful Search:** Full-text query combined with filters for note type, folder, tag, attachment type, pinned/locked status, and date range.
- **Archive & Trash:** Configurable auto-purge retention (`7`, `14`, `30`, `90` days, or `Never`) with one-tap restore or empty trash.

### Rich & Markdown Editor
- **Flexible Formats:** Switch between plain text, Markdown preview/syntax toolbar (`Aa`), alignment options, reading mode, and distraction-free full-screen editing.
- **Interactive Checklists:** Nested/indented checklist rows, inline completion toggles, automatic move-checked-to-bottom option, and live `done/total` progress indicators.
- **Productivity Tools:** Undo/redo stacks, Find & Replace, word/character metrics, custom card colors, and automatic Version History snapshots (up to 30 revisions per note with one-tap restore).
- **Auto-Save:** Debounced automatic persistence plus exit snapshots.

### Drawing Canvas & Image Viewer
- **Smooth Vector Ink Engine:** Quadratic Bezier midpoint curve smoothing, rounded caps/joins, historical pointer event batching, and hardware stylus/touch pressure sensitivity (`DrawingModels.kt`, `DrawingCanvasScreen.kt`).
- **5 Drawing Tools:** `Pen`, `Pencil`, `Marker`, `Highlighter`, and true offscreen `BlendMode.Clear` / `PorterDuff.Mode.CLEAR` `Eraser`.
- **Customizable Surface & Guides:** Switch between `Dark`, `Light`, and `Transparent` (alpha-preserving) surfaces paired with `Blank`, `Lined`, `Grid`, or `Dotted` guides, plus size & opacity sliders.
- **Accurate Zoom & Pan:** Inverse viewport-to-canvas coordinate transformation ensures strokes land pixel-accurately at any zoom level (`1x–5x`), with a one-tap zoom reset pill.
- **Editable Drawings:** Saves both a validated atomic PNG export and serialized editable stroke metadata (`drawingDataJson` in Room DB v2) so any drawing can be reopened and modified in place without creating duplicate attachments.
- **Draft Recovery & Save Safety:** Auto-saves unsaved strokes to app cache for crash/closure recovery, prompts before discarding unsaved edits, prevents double-save taps, and preserves existing files if export fails.
- **Full-Screen Image Viewer (`ImageViewerOverlay.kt`):** Inset-safe edge-to-edge viewer supporting pinch-to-zoom, pan, double-tap zoom, transparent checkerboard contrast for sketches, 90° rotation, margin/center crop presets, SAF `Save Copy`, `FileProvider` sharing, renaming, deletion, on-device ML Kit OCR text extraction, and error states with retry.

### Voice Notes & Media Attachments
- **Voice Recorder (`VoiceRecorderDialog`):** Local AAC/M4A recording via `MediaRecorder` with pause/resume, live monochrome amplitude waveform, and optional on-device `SpeechRecognizer` transcription.
- **Zero-Permission Media Selection:** Uses Android's `PickVisualMedia` photo picker and SAF `OpenDocument` for images and documents, plus runtime-permission-gated Camera capture.
- **Attachments Manager:** Storage breakdown across database, images, audio, drawings, and documents (`Settings` → `Files`).

### Privacy & Vault Security
- **AES-256-GCM Note & Attachment Encryption (`CryptoManager.kt`):** Hardware-backed `AndroidKeyStore` key encrypts locked note titles, content, checklist payloads, attachment files, extracted OCR/transcript text, and editable drawing JSON—clearing plaintext SQL columns while locked.
- **App & Note Lock:** 100,000-iteration `PBKDF2WithHmacSHA256` PIN authentication with constant-time verification and `BiometricPrompt` support.
- **Privacy Controls:** Configurable auto-lock timeouts, hidden locked note previews on the home feed, and `FLAG_SECURE` screenshot/recents protection.

### Reminders & Home Screen Widgets
- **Local Reminders (`ReminderScheduler.kt`):** Scheduled via `AlarmManager` with `One-time`, `Daily`, `Weekly`, `Monthly`, and `Custom days` repeat intervals, notification `Complete` / `Snooze` actions, and `BootReceiver` rescheduling after device reboot.
- **7 Native Android Widgets (`WidgetProviders.kt`):**
  1. `QuickCaptureWidgetProvider` — Instant text, checklist, voice, drawing, and search shortcuts
  2. `PinnedNotesWidgetProvider` — Live list of pinned notes
  3. `ChecklistWidgetProvider` — Interactive home screen checklist with inline item toggling
  4. `RecentNotesWidgetProvider` — Recently modified notes
  5. `SingleNoteWidgetProvider` — Pin any specific note via `SingleNoteWidgetConfigActivity`
  6. `ReminderWidgetProvider` — Upcoming reminders with one-tap completion
  7. `MinimalShortcutWidgetProvider` — Compact monochrome launcher shortcuts

### Backup, Export & Import
- **Full `.notenode` Backups (`BackupExportManager.kt`):** Exports all notes, folders, tags, reminders, attachments, and editable `drawingDataJson` into a ZIP archive with optional password encryption (PBKDF2 + AES-GCM). Restores deduplicate safely.
- **Document Export:** Export individual notes, selections, or folders to `.txt`, `.md`, `.html`, or `.pdf` via Android Storage Access Framework (`CreateDocument`).
- **Import:** Import notes, checklists, and labels directly from **Google Keep Takeout** (`.json` / `.zip`), Markdown (`.md`), or plain text (`.txt`).

---

## Tech Stack

| Category | Technology |
| :--- | :--- |
| **Language** | Kotlin |
| **UI** | Jetpack Compose, Material 3, Material Icons Extended, Edge-to-Edge |
| **Local Database** | Room (`2.7.0`) with KSP & `MIGRATION_1_2` |
| **Preferences** | Jetpack DataStore Preferences (`1.1.7`) |
| **Concurrency** | Kotlin Coroutines & StateFlow (`collectAsStateWithLifecycle`) |
| **Image Loading** | Coil Compose (`2.7.0`) |
| **On-Device OCR** | Google ML Kit Text Recognition (`16.0.1`) |
| **Security** | Android Keystore (AES-256-GCM), PBKDF2-HMAC-SHA256, `androidx.biometric` |
| **Widgets & Scheduling** | AppWidget `RemoteViewsService`, `AlarmManager`, `BroadcastReceiver` |
| **Testing** | JUnit 4, Robolectric (`4.16.1` with Native Graphics), Compose UI Test, Coroutines Test |

---

## Architecture & Project Structure

NoteNode follows an **MVVM + Repository** architecture with single-source-of-truth Room persistence and reactive `Flow` streams.

```text
app/src/main/java/com/example/
├── MainActivity.kt                  # Edge-to-edge host, navigation backstack, SAF & widget intent routing
├── NoteNodeApplication.kt           # App-scoped Room, Preferences, Repository, auto-backup & trash purge
├── data/
│   ├── backup/
│   │   └── BackupExportManager.kt   # .notenode ZIP backup/restore, TXT/MD/HTML/PDF export, Keep import
│   ├── local/
│   │   ├── NoteEntities.kt          # Note, ChecklistItem, Folder, Tag, Attachment, Reminder, Version entities
│   │   ├── NoteDaos.kt              # Room DAOs with reactive Flow queries
│   │   └── NoteNodeDatabase.kt      # Room database (v2) with MIGRATION_1_2
│   ├── preferences/
│   │   └── UserPreferencesRepository.kt # Theme, layout, lock/timeout, editor, reminder & trash settings
│   └── repository/
│       └── NoteNodeRepository.kt    # Business logic, AES locking/unlocking, attachment lifecycle, tags/reminders
├── drawing/
│   └── DrawingModels.kt             # DrawStroke/Document models, Bezier engine, JSON codec, draft & PNG exporter
├── notifications/
│   ├── BootReceiver.kt              # Reschedules pending alarms on reboot/app update
│   ├── ReminderReceiver.kt          # Notification builder + Complete/Snooze actions
│   └── ReminderScheduler.kt         # AlarmManager scheduling & notification channel setup
├── security/
│   └── CryptoManager.kt             # Keystore AES-256-GCM vault, PBKDF2 PIN hashing, password-locked archives
├── ui/
│   ├── NoteNodeViewModel.kt         # Central state, search filtering, lock/unlock session, batch actions
│   ├── components/
│   │   └── DottedComponents.kt      # DotMatrixHeading, NothingCard, NothingCheckbox, waveforms, nav bar/rail
│   ├── editor/
│   │   ├── NoteEditorComponents.kt  # Checklist rows, audio player card, document card, Markdown renderer
│   │   ├── NoteEditorDialogs.kt     # Appearance, Find/Replace, Version History, Tags, Folders, Reminders, Export
│   │   └── NoteEditorScreen.kt      # Full note editor, inline attachment previews, photo/camera/doc pickers
│   ├── screens/
│   │   ├── ArchiveTrashSettingsScreens.kt
│   │   ├── DrawingCanvasScreen.kt   # Vector drawing canvas, Nothing OS toolbar, draft recovery
│   │   ├── FoldersAndTagsScreens.kt
│   │   ├── ImageViewerOverlay.kt    # Full-screen zoomable viewer, rotate/crop/save-copy/OCR
│   │   ├── NotesHomeScreen.kt       # Home feed, filter chips, pinned & masonry grid/list cards
│   │   ├── OnboardingAndLockScreens.kt
│   │   ├── RemindersAndSearchScreens.kt
│   │   └── VoiceAndDrawingScreens.kt # VoiceRecorderDialog
│   └── theme/
│       ├── Color.kt                 # AMOLED monochrome + Nothing Red color schemes
│       ├── Theme.kt                 # Dynamic theme configuration & LocalNoteNodeColors
│       └── Type.kt                  # Bundled Doto, Inter, and JetBrains Mono font families
├── util/
│   ├── DateTimeUtils.kt
│   └── FileAttachmentHelper.kt      # FileProvider sharing, SAF copy, image rotate/crop, ML Kit OCR
└── widget/
    ├── NoteListRemoteViewsService.kt
    ├── SingleNoteWidgetConfigActivity.kt
    └── WidgetProviders.kt           # 7 Nothing-style AppWidget providers & WidgetUpdater
```

---

## Permissions

NoteNode adheres to least-privilege Android permissions (no broad `READ_EXTERNAL_STORAGE` or media-library permissions):

| Permission | Type | Purpose |
| :--- | :--- | :--- |
| `VIBRATE` | Normal | Reminder haptic alerts |
| `RECEIVE_BOOT_COMPLETED` | Normal | Restore scheduled reminders after reboot |
| `USE_BIOMETRIC` | Normal | Fingerprint / face unlock via `BiometricPrompt` |
| `RECORD_AUDIO` | Runtime (on demand) | Voice note recording |
| `CAMERA` | Runtime (on demand) | Capturing photos directly into notes |
| `POST_NOTIFICATIONS` | Runtime (Android 13+, on demand) | Displaying scheduled reminder notifications |

Media selection, document picking, backups, and exports run through Android's zero-permission **Photo Picker** (`PickVisualMedia`) and **Storage Access Framework** (`OpenDocument` / `CreateDocument`).

---

## Getting Started

### Prerequisites
- **JDK:** 11 or newer
- **Android SDK:** Compile SDK `36` (Min SDK `24`, Target SDK `36`)
- **Gradle / Android Studio:** Recent Android Studio (Meerkat / Narwhal or newer) with AGP `9.1.1`

### Build the App

1. Clone the repository:
   ```bash
   git clone <your-repo-url>
   cd NoteNode
   ```
2. Build the debug APK using Gradle:
   ```bash
   ./gradlew assembleDebug
   ```
   *(Or open the project directly in Android Studio and press **Run**.)*

---

## Running Tests

The project includes unit, database, cryptography, backup/import, Robolectric Native Graphics (PNG export & pixel validation), and Jetpack Compose UI tests:

```bash
./gradlew :app:testDebugUnitTest
```

### Test Suites (`app/src/test/java/com/example/`)
- **`DrawingWorkflowTest.kt`** — Verifies white-on-dark, black-on-light, and alpha-preserving transparent PNG exports, `PorterDuff.Mode.CLEAR` erasing, inverse zoom/pan coordinate mapping, editable `drawingDataJson` serialization roundtrips, in-place drawing edits without duplicate rows, lock encryption/backup preservation, draft recovery, compact toolbar layout, and viewer error/retry states.
- **`NoteNodeRobolectricTest.kt`** — Covers PBKDF2 PIN hashing, password-encrypted backup archives, note creation/locking/unlocking/trash lifecycle, folder/tag merging, recurring reminders, Google Keep Takeout JSON import, and Home Screen Compose rendering.
- **`ExampleUnitTest.kt` & `ExampleRobolectricTest.kt`** — Baseline JVM and application context verification.
