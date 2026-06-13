# Project Structure: Poem Notebook v2

## Module Layout
```
app/src/main/java/ir/mmd/androidDev/poemNotebook/
├── MainActivity.kt                  # Single activity, Compose host, predictive back
├── data/
│   ├── database/
│   │   ├── AppDatabase.kt           # Room DB singleton (v2, 3 entities)
│   │   ├── Entities.kt              # FolderEntity, NoteEntity, BlockEntity
│   │   └── Daos.kt                  # FolderDao, NoteDao, BlockDao
│   └── repository/
│       ├── PoetryRepository.kt      # DB access layer (all suspend + Flow)
│       └── BackupHelper.kt          # ZIP export/import, HTML migration
├── ui/
│   ├── viewmodel/
│   │   └── PoetryViewModel.kt       # Single ViewModel, all app state
│   ├── screens/
│   │   ├── ExplorerScreen.kt        # File browser, folders, notes, FAB
│   │   ├── NoteEditorScreen.kt      # Block editor, tags, share, markdown
│   │   ├── SearchScreen.kt          # Full-text search with filters
│   │   └── SettingsScreen.kt        # Language, theme, backup/restore
│   ├── translation/
│   │   └── Translations.kt          # Manual Farsi/English string maps
│   ├── theme/
│   │   ├── Color.kt                 # ProseLight/ProseDark palettes
│   │   ├── Theme.kt                 # MaterialTheme wrapper
│   │   └── Type.kt                  # Typography (minimal override)
│   └── predictiveback/
│       └── PredictiveBackState.kt   # Gesture state + composable helper
```

## Naming Conventions
- **Entities**: `FooEntity` (Room `@Entity`)
- **DAOs**: `FooDao` (Room `@Dao`)
- **Screens**: `FooScreen` (Composable function, stateless-ish)
- **ViewModel**: `PoetryViewModel` (single, owns all state)
- **Translations**: `Translations.get(key, isFarsi)` pattern

## Architectural Pattern
- **Single ViewModel** — `PoetryViewModel` holds all state, no screen-specific VMs
- **Screen switching** — `activeScreen` string, not navigation graph
- **Repository pattern** — `PoetryRepository` wraps all DAO calls, dispatches to `Dispatchers.IO`
- **No DI** — manual `AppDatabase.getDatabase(application)` in ViewModel init
- **BackupHelper** — static `object` with suspend functions, not injected

## Compose Patterns
- **Stateful wrapper** reads from ViewModel, passes data down
- **LazyColumn** uses `key = { "prefix_${it.id}" }` for stable keys
- **RTL** — `CompositionLocalProvider(LocalLayoutDirection provides layoutDirection)` at root. Let Compose's automatic layout direction handle child component order and layout mirroring; do not manually reverse elements or swap alignments/arrangements based on language flags (e.g., `isFarsi`).
- **AutoMirrored Icons** — Use `Icons.AutoMirrored` icons directly (e.g. `Icons.AutoMirrored.Rounded.KeyboardArrowLeft`) instead of manually selecting left/right arrows based on language.
- **Animations** — `animateFloatAsState` + `spring()` for card entrances
- **Dialogs** — `AlertDialog` composed at screen level, driven by `var show*` booleans

## Import Patterns
- `androidx.compose.material.icons.rounded.*` (extended icons)
- `androidx.compose.material.icons.automirrored.rounded.*` (RTL-safe arrows)
- `org.json.JSONObject` / `JSONArray` for table serialization and backup
- `kotlinx.coroutines.launch` + `withContext(Dispatchers.IO)` in repository
