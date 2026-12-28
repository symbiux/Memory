# Memory Build Progress

## Current Phase
- **Completed:** Phase 0 (Setup), Phase 1 (Gallery), Phase 2 (Organize + Light/Dark mockup redesign)
- **Next:** Phase 3 — Share (waiting for `NEXT`)

## What Was Built (Phase 2)
- **Light & Dark UI restyle (matching attached mockups):**
  - Updated `FloatingBottomBar` to match the attached Light and Dark mockups (`01-Photos`, `03-Albums`, `19-Photos-dark`, `20-Albums-dark`): dark floating pill (`#101820` Light / `#1A2430` Dark) with a white active pill and black (`#101820`) active text/icon, and white inactive text/icon. *Note: this supersedes the earlier blue-fill bottom-tab note because the latest prompt explicitly requested matching the attached UI images.*
  - Updated `MemoryMessage` (dark pill with checkmark + Undo action), `MemoryTopHeader` (`CircularBackHeader` and 48 dp circular icon buttons), and `ic_memory_logo.xml` (photo-stack logo).
  - Kept bundled **Manrope** font across all 15 Material 3 typography slots.
- **Database migration (v2 → v3):** Added `AlbumEntity` (`custom_albums`), `AlbumMediaEntity` (`album_media`), `MediaPlaceEntity` (`media_places`), and `TrashItemEntity` (`trash_items` with journal states `COPYING`, `VERIFIED`, `DELETED`, `RESTORING`), plus `AlbumDao`, `MediaPlaceDao`, and `TrashDao`. Bumped `MemoryDatabase` to version 3 with explicit `MIGRATION_2_3` (no destructive migration) and exported schema `3.json`.
- **Smart & Custom Albums (`AlbumsScreen` + `AlbumDetailScreen` + `AlbumPickerSheet`):**
  - "Sorted for you" 3-column grid: `Camera`, `Screenshots`, `Screen recordings`, `WhatsApp`, `Downloads`, `Large videos` (≥ 50 MB), and `Places`.
  - "My albums" 2-column landscape cards: create, rename, reorder (Move up / Move down), delete (never deletes photos), and add/remove selected items.
- **Offline Places (`PlacesLookup` + `geonames_cities.tsv`):**
  - Bundled compact offline world city list (~165 major cities, GeoNames CC BY 4.0) with Haversine nearest-city matching (120 km radius, else "No location").
  - Added `ACCESS_MEDIA_LOCATION` manifest permission and uses `MediaStore.setRequireOriginal` + `android.media.ExifInterface` without logging coordinates.
- **Hold-to-select & batch actions (`GalleryScreen`):**
  - Long-press enters selection mode with `X`, count + total size summary, `Select all`, `Date | Location` grouping toggle, `All | Photos | Videos` filter pills, group circle selectors, drag-to-select with edge auto-scroll, and dark floating action pill (`Album`, `Favourite`, `Delete`).
- **Safe Trash & 60-day cleanup (`TrashManager`, `TrashScreen`, `TrashCleanupWorker`):**
  - Disk-space check (16 MB headroom), copies to `filesDir/trash/<id>.bin`, `flush()` + `fd.sync()`, read-back SHA-256 verification, journal states (`COPYING` → `VERIFIED` → `DELETED` / `RESTORING`), `MediaStore.createDeleteRequest`, discards copies on cancel/failure (keeping originals), Undo restore with SHA-256 verification, permanent delete, Empty Trash confirmation, and daily offline WorkManager purge (60-day retention). `reconcileOnStartup()` runs on DB open.
- **Settings, Customize, About, Licences & First-time guide:**
  - `SettingsScreen` split from `AboutScreen` (accent `Customize` hero card, `Gallery` → `Trash`, `Privacy` → `App permissions`, `About` → `About Memory`, plus Phase 0 DB check and debug-only Nearby entry).
  - `CustomizeScreen` with live preview card, 4 accent swatches, `Light | Dark | Auto` + `See full dark mode` toggle, `2 | 3 | 4 | 5` photos per row, `Square | Soft | Round` corners, `Show place names`, `Show video length`, and `Reset`.
  - `AboutScreen` and `LicencesScreen` (including GeoNames CC BY 4.0 and Manrope OFL 1.1).
  - `FirstTimeGuideScreen` updated to cover hold-to-select, Delete, Albums, and Trash (scrollable body so bottom button stays reachable on compact screens).
  - `MediaViewerScreen` updated with circular dark back button, timestamp + city subtitle, bottom thumbnail filmstrip, and dark pill bar (`Favourite`, `Info`, `Delete`).
- **App version:** Bumped to `0.3.0-phase2` (`versionCode = 3`).

## Libraries Added in Phase 2
- `androidx.work:work-runtime-ktx:2.12.0` (daily offline Trash cleanup; approved in project spec).
- Uses framework `android.media.ExifInterface` (no extra library).

## Phase 2 Files Added / Changed
- Config & assets: `gradle/libs.versions.toml`, `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`, `app/src/main/assets/geonames_cities.tsv`, `app/src/main/res/drawable/ic_memory_logo.xml`, `app/src/main/res/values/strings.xml`
- Data & DB: `app/src/main/java/com/symbiux/memory/MemoryApplication.kt`, `app/src/main/java/com/symbiux/memory/data/{MemoryAppContainer,MemoryRepository}.kt`, `app/src/main/java/com/symbiux/memory/data/db/{MemoryEntities,MemoryDatabase}.kt`, `app/src/main/java/com/symbiux/memory/data/media/{MediaItem,MediaStoreReader,MediaDateGrouper}.kt`, `app/src/main/java/com/symbiux/memory/data/albums/AlbumClassifier.kt`, `app/src/main/java/com/symbiux/memory/data/places/PlacesLookup.kt`, `app/src/main/java/com/symbiux/memory/data/trash/{TrashManager,TrashCleanupWorker}.kt`
- Schema: `app/schemas/com.symbiux.memory.data.db.MemoryDatabase/3.json`
- UI: `app/src/main/java/com/symbiux/memory/ui/theme/Color.kt`, `app/src/main/java/com/symbiux/memory/ui/components/{FloatingBottomBar,MemoryMessage,MemoryTopHeader}.kt`, `app/src/main/java/com/symbiux/memory/ui/{MemoryApp,MemoryViewModel}.kt`, `app/src/main/java/com/symbiux/memory/ui/screens/{FirstTimeGuideScreen,SettingsAndAboutScreen,CustomizeScreen,AboutScreen,LicencesScreen,TrashScreen,AlbumsScreen,GalleryScreen,MediaViewerScreen}.kt`
- Tests: `app/src/test/java/com/symbiux/memory/{DatabaseMigration1To2Test,DatabaseMigration2To3Test,TrashManagerTest,PlacesAndAlbumsTest,MemoryPhase2UiTest,MemoryUiPhase0Test,MemoryPhase1UiTest}.kt`

## Phase 2 Test Results
- Debug APK build (`compile_applet` after final fixes): **Pass**
- Release Kotlin compile (`:app:compileReleaseKotlin`): **Pass**
- Merged manifest offline guards (`:app:verifyDebugNoInternet`, `:app:verifyReleaseNoInternet`): **Pass** (0 `INTERNET` permissions)
- Unit & Robolectric suite (`:app:testDebugUnitTest`, **32/32 tests**): **Pass**
  - `DatabaseMigration1To2Test` (full v1 → v2 → v3 chain): **Pass**
  - `DatabaseMigration2To3Test`: **Pass**
  - `TrashManagerTest`: **Pass**
  - `PlacesAndAlbumsTest`: **Pass**
  - `MemoryPhase2UiTest`: **Pass**
  - `MemoryPhase1UiTest`: **Pass**
  - `MemoryUiPhase0Test`: **Pass**
  - Earlier Phase 0/1 tests (`MemoryPhase0RobolectricTest`, `MediaDateGrouperTest`, `Sha256HelperTest`, `DatabaseKeyManagerTest`, templates): **Pass**
- **Real `MediaStore.createDeleteRequest` & restore on device**: **Not run** (requires real Android phone)
- **Real EXIF GPS city lookup with `ACCESS_MEDIA_LOCATION`**: **Not run** (requires real Android phone)
- **Drag-to-select & edge auto-scroll touch feel**: **Not run** (requires real Android phone)
- **Phase 1 device-only checks (10,000-item scroll/OOM, real media playback, Android 14+ partial/revoked permissions)**: **Not run**
- **Phase 0 device-only checks (signed release APK, deliberate `INTERNET` failure test, native SQLCipher header check, two-phone Nearby 100 MB SHA-256 test)**: **Not run**

## APK Size
- Debug APK (`app/build/outputs/apk/debug/app-debug.apk`): **76 MB** (unminified debug build with SQLCipher, Coil, Media3, WorkManager, offline GeoNames asset, and debug-only Nearby Connections for both ARM ABIs).
