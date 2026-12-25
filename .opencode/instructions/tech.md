# Tech Stack: Poem Notebook v2

## Core
- **Kotlin** 2.5.0
- **AGP** 9.5.3
- **Compile/Target SDK** 37, **Min SDK** 24

## UI
- **Jetpack Compose** (BOM 2026.12.00)
- **Material 3 Expressive** (1.5.0) with custom light/dark color schemes
- **Coil** 3.7.0 (image loading)

## Data
- **Room** 2.8.5 (database, KSP-processed)
- **3 entities**: FolderEntity, NoteEntity, BlockEntity
- **KSP** 2.3.16 (annotation processing for Room)

## Networking
- None. Retrofit, Moshi and OkHttp are commented out in `app/build.gradle.kts`

## Testing
- **JUnit** 4.13.2
- **Robolectric** 4.18.1
- **Roborazzi** 1.83.0 (`./gradlew testDebugUnitTest -Proborazzi.test.record=true` saves every screen to `app/build/screens`)
- **Compose UI Test** (JUnit4)

## Build & Config
- **Secrets Gradle Plugin** 2.0.1 (`.env` files)
- **Kotlin Compose Plugin** 2.5.0
- **Version catalog**: `gradle/libs.versions.toml`

## Technical Constraints
- Single-module, single-activity (Compose-only, no XML layouts)
- Manual DI — no Hilt/Dagger, ViewModel instantiates `AppDatabase` directly
- No Jetpack Navigation — screen switching via `screenStack` in ViewModel
- UI state via `mutableStateOf` — not `StateFlow`-based UDF
- Room migrations are written by hand, see the database skill
- No ProGuard/R8 consumer rules for Room entities
