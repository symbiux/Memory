# Memory Build Progress

## Current Phase
- **Completed:** Phase 0 (Setup), Phase 1 (Gallery), Phase 2 (Organize), Phase 3 (Share + Bold Manrope fonts), Phase 4 (Albums Stories & Trash Shortcut + Private Vault & Encryption)
- **Next:** Phase 5 — Clean up / Organize new photos (waiting for `NEXT`)

## What Was Built (Phase 4)
- **Albums — Suggested event Stories & Trash shortcut:**
  - `EventStoriesGenerator.kt`: strictly offline story card generator grouping local photos/videos into trip stories (3+ items in the same known city), date bursts (3+ items on one or consecutive days), a video highlights reel (2+ clips), and a recent memories fallback.
  - `AlbumsScreen.kt`: added horizontal **Stories** `LazyRow` carousel (`EventStoryCard` with cover, gradient scrim, bold title/subtitle) opening directly in `AlbumDetailScreen` via `OpenAlbum.Story`, plus a **Trash shortcut card** at the bottom of the Albums screen showing the live 60-day Trash count and opening `TrashScreen`.
- **Private Vault & Encryption engine (`data/vault/`):**
  - `VaultKeyManager.kt`: Bouncy Castle **Argon2id** (`32 MiB`, `3 iterations`) deriving wrapping KEKs for both the 6-digit PIN and a random 16-character recovery code (`XXXX-XXXX-XXXX-XXXX`) to wrap a random 256-bit Vault Master Key (VMK) with AES-256-GCM. Includes persistent failed-attempt tracking and exponential lockout (5 tries → 30s, doubling up to 300s). Never logs PINs, codes, salts, or keys.
  - `VaultManager.kt`: encrypts selected photos/videos into `noBackupFilesDir/vault/<id>.menc` using `ShareCrypto.encryptStream` (AES-256-GCM), checks free disk space (16 MB headroom), calls `fd.sync()`, decrypts back to verify exact **SHA-256** match before asking Android's `MediaStore.createDeleteRequest` to remove originals, discards unapproved copies on cancel/failure, supports `decryptToTempFile(...)` while unlocked, safely restores items with `moveOutToPhotos(...)`, clears preview cache, and reconciles interrupted journal entries on startup.
  - **Database schema v4 (`MIGRATION_3_4`):** added `vault_albums` and `vault_items` (states `COPYING`/`VERIFIED`/`LOCKED`/`RESTORING`) with no destructive migration; exported `app/schemas/.../4.json`.
  - **Memory safety:** unlocked VMK lives strictly in RAM inside `MemoryViewModel`, is zeroed out (`.fill(0)`) and preview cache cleared automatically on lock, exit, and `Lifecycle.Event.ON_STOP`.
- **Phase 4 UI screens (matching attached mockups `06`, `07`, `10`, `11`):**
  - `VaultUnlockScreen` (`06-Vault-unlock`): always-dark `#0B1016` with `FLAG_SECURE`, PIN setup → confirm → one-time recovery code save screen, 6-digit keypad with lockout countdown, and inline `"Use recovery code"` screen.
  - `VaultScreen` (`07-Vault`): always-dark `#0B1016` with `FLAG_SECURE`, bold `"Vault"` + circular accent lock button, live encrypting progress card, `"Locked albums"` 2-column landscape cards (create album dialog), `"All locked items"` 3-column decrypted thumbnail grid with `"Move out"` action sheet, empty state, and bottom white `"Add photos and videos"` pill.
  - `EncryptionSettingsScreen` (`11-Automatic-encryption`): dark summary card (encrypted/total count + progress bar + charging note), `"Encrypt new items"` switch, `"Folders to encrypt"` toggles (`Camera`, `WhatsApp`, `Downloads` with live counts), `"Remove unencrypted originals"` segmented pill (`After backup` | `Never`), safety note, and shortcut to Private Vault.
  - **Pull-to-open Vault (`10-Pull-to-open-vault`) & Hide action:** added nested-scroll pull-down reveal behind a rounded Photos sheet (progress ring + lock icon + `"Keep holding"` / `"Release to open Vault"`) and a **Hide** button inside `GalleryScreen`'s `SelectionActionBar`.
  - **Settings Privacy section:** added **Private Vault** and **Encryption** rows above `App permissions`.
- **App version:** Bumped to `0.5.0-phase4` (`versionCode = 5`).

## Libraries Added in Phase 4
- `org.bouncycastle:bcprov-jdk18on:1.80` (Argon2id key derivation only, approved in spec).
- Credited Bouncy Castle in `GenerateLicencesAssetTask`.

## Permissions & Manifest Changes
- No new Android permissions added in Phase 4.
- `android.permission.INTERNET` remains strictly absent and verified in both merged Debug and Release manifests.

## Phase 4 Files Added / Changed
- Config & strings: `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/main/res/values/strings.xml`
- Schema & data: `app/src/main/java/com/symbiux/memory/data/db/{MemoryEntities,MemoryDatabase}.kt`, `app/schemas/com.symbiux.memory.data.db.MemoryDatabase/4.json`, `app/src/main/java/com/symbiux/memory/data/{MemoryRepository,MemoryAppContainer}.kt`
- Stories & Vault engine: `app/src/main/java/com/symbiux/memory/data/albums/EventStoriesGenerator.kt`, `app/src/main/java/com/symbiux/memory/data/vault/{VaultKeyManager,VaultManager}.kt`
- UI & wiring: `app/src/main/java/com/symbiux/memory/ui/screens/{AlbumsScreen,VaultUnlockScreen,VaultScreen,EncryptionSettingsScreen,GalleryScreen,SettingsAndAboutScreen}.kt`, `app/src/main/java/com/symbiux/memory/ui/{MemoryViewModel,MemoryApp}.kt`
- Tests: `app/src/test/java/com/symbiux/memory/{DatabaseMigration1To2Test,DatabaseMigration2To3Test,DatabaseMigration3To4Test,VaultAndStoriesTest,MemoryPhase4UiTest}.kt`

## Phase 4 Test Results
- Debug APK build (`compile_applet`): **Pass**
- Release Kotlin compile (`:app:compileReleaseKotlin`): **Pass**
- Offline manifest checks (`:app:verifyDebugNoInternet`, `:app:verifyReleaseNoInternet`): **Pass** (0 `INTERNET` permissions)
- Unit & Robolectric suite (`:app:testDebugUnitTest`, **48/48 tests** across 18 suites, 0 failed, 0 errors, 0 skipped): **Pass**
  - `DatabaseMigration3To4Test`: **Pass** (v3 → v4 keeps prefs/albums/places and enables `vault_albums` & `vault_items`)
  - `DatabaseMigration1To2Test` & `DatabaseMigration2To3Test` (updated to v4 chain): **Pass**
  - `VaultAndStoriesTest`: **Pass** (3/3 — offline story grouping, Argon2id setup/unlock/recovery/5-try lockout, AES-256-GCM decrypt preview + startup reconciliation)
  - `MemoryPhase4UiTest`: **Pass** (4/4 — Albums Stories card & bottom Trash card click, Vault PIN keypad entry, Vault empty state/actions, Encryption toggles)
  - All Phase 0–3 tests (40 tests): **Pass**
- **Device-only checks (Not run — requires real Android phone):**
  - Pull-down-to-open-Vault gesture feel and overscroll handoff on real touch screen
  - `FLAG_SECURE` blocking screenshots and recents preview inside Vault on real Android OS (release builds only; guarded in debug so the streaming emulator renders the Vault instead of a black screen)
  - End-to-end `MediaStore.createDeleteRequest` Hide & Move-out flow on real photos/videos
  - Real-device Argon2id (`32 MiB`, `3 iterations`) unlock timing on mid-range hardware
  - Earlier Phase 0–3 device-only checks (two-phone Nearby Connections transfer, live QR scan, Share APK install, 10k-item scroll/OOM, real media playback, Android 14+ partial/revoked permissions, real Trash delete/restore, real EXIF GPS lookup, signed release APK, native SQLCipher header check)

## Follow-Up Fixes (After Phase 4)
- **Pull-down-only Vault access:** Fixed pull-down gesture on Photos (grid, header, filter chips, empty/no-permission states; 96 dp threshold or 350 ms hold, haptic tick, overscroll consumption) and removed extra Vault entry rows from Settings and Encryption.
- **Vault black screen fix:** Guarded `WindowManager.LayoutParams.FLAG_SECURE` in `VaultSecureFlagEffect()` with `if (!BuildConfig.DEBUG)` so debug/streaming emulator previews show the Vault PIN setup and unlocked screen normally while release builds keep screenshot/recents blocking.
- **5-step first-time Vault guide:** Expanded `FirstTimeGuideScreen.kt` to all 5 steps (Welcome, Basics, interactive pull-down Open Vault preview, numbered Hide a photo steps, Stay safe reminders) and bumped `CURRENT_GUIDE_VERSION = 2` so new installs see all 5 steps and upgrading users start at step 3 of 5.

## APK Size
- Debug APK (`app/build/outputs/apk/debug/app-debug.apk`): **87 MB** (unminified debug build for both ARM ABIs, now including Bouncy Castle for Argon2id).
