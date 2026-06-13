# Tech Stack: Poem Notebook v2

## Core
- **Kotlin** 2.2.10
- **AGP** 9.2.1
- **Compile/Target SDK** 36, **Min SDK** 24

## UI
- **Jetpack Compose** (BOM 2026.05.01)
- **Material 3** with custom light/dark color schemes
- **Coil** 2.7.0 (image loading)

## Data
- **Room** 2.8.4 (database, KSP-processed)
- **3 entities**: FolderEntity, NoteEntity, BlockEntity
- **KSP** 2.3.5 (annotation processing for Room + Moshi)

## Networking (present, unused)
- **Retrofit** 2.12.0, **Moshi** 1.15.2, **OkHttp** 4.12.0

## Testing
- **JUnit** 4.13.2
- **Robolectric** 4.16.1
- **Roborazzi** 1.59.0 (screenshot testing)
- **Compose UI Test** (JUnit4)

## Build & Config
- **Secrets Gradle Plugin** 2.0.1 (`.env` files)
- **Kotlin Compose Plugin** 2.2.10
- **Version catalog**: `gradle/libs.versions.toml`

## Technical Constraints
- Single-module, single-activity (Compose-only, no XML layouts)
- Manual DI — no Hilt/Dagger, ViewModel instantiates `AppDatabase` directly
- No Jetpack Navigation — screen switching via `activeScreen` string in ViewModel
- UI state via `mutableStateOf` — not `StateFlow`-based UDF
- Room `fallbackToDestructiveMigration(false)` — no migration strategy yet
- No ProGuard/R8 consumer rules for Room entities
