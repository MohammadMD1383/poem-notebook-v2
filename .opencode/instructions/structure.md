# Project Structure: Poem Notebook v2

## Module Layout
```
app/src/main/java/ir/mmd/androidDev/poemNotebook/
├── MainActivity.kt        # Single activity, Compose host, screen transitions, predictive back, shared text
├── data/
│   ├── database/          # Room DB (v4), entities, DAOs, migrations
│   ├── model/             # BlockType, ExplorerItem, SearchResultItem
│   ├── repository/        # PoetryRepository, BackupHelper (ZIP), HtmlImporter (v1 app)
│   ├── richtext/          # RichText + spans, inline Markdown
│   ├── search/            # SearchEngine (pure, in memory)
│   └── utils/             # Tags, TextNormalizer, Markdown import/export, dates, media files
└── ui/
    ├── viewmodel/         # PoetryViewModel: single ViewModel, all app state
    ├── editor/            # NoteEditor (editing rules, no Android types), fields, blocks, toolbar, share image
    ├── screens/           # Explorer, NoteEditor, Search, Settings, Trash
    ├── components/        # Cards, sheets, dialogs, folder picker, breadcrumbs
    ├── theme/             # Palettes, typography, reader fonts
    ├── translation/       # Translations: Farsi/English maps with the same keys
    └── utils/             # Drag and drop, documents and sharing
app/schemas/               # Exported Room schemas, needed by MigrationTest
```

## Naming Conventions
- **Entities**: `FooEntity` (Room `@Entity`)
- **DAOs**: `FooDao` (Room `@Dao`)
- **Screens**: `FooScreen` (Composable function, stateless-ish)
- **ViewModel**: `PoetryViewModel` (single, owns all state)
- **Translations**: `Translations.get(key, isFarsi)` pattern

## Architectural Pattern
- **Single ViewModel** — `PoetryViewModel` holds all state, no screen-specific VMs
- **Screen switching** — `screenStack` of strings, not navigation graph
- **Repository pattern** — `PoetryRepository` wraps all DAO calls, multi-step writes in transactions
- **No DI** — manual `AppDatabase.getDatabase(application)` in ViewModel init
- **BackupHelper** — static `object` with suspend functions, not injected

## Compose Patterns
- **Stateful wrapper** reads from ViewModel, passes data down
- **LazyColumn** uses `key = { "prefix_${it.id}" }` for stable keys
- **RTL** — `CompositionLocalProvider(LocalLayoutDirection provides layoutDirection)` at root. Let Compose's automatic layout direction handle child component order and layout mirroring; do not manually reverse elements or swap alignments/arrangements based on language flags (e.g., `isFarsi`).
- **AutoMirrored Icons** — Use `Icons.AutoMirrored` icons directly (e.g. `Icons.AutoMirrored.Rounded.KeyboardArrowLeft`) instead of manually selecting left/right arrows based on language.
- **Animations** — take specs from `MaterialTheme.motionScheme`; notes open with a shared bounds transition
- **Dialogs and sheets** — composed at screen level, driven by one nullable state per screen

## Import Patterns
- `androidx.compose.material.icons.rounded.*` (extended icons)
- `androidx.compose.material.icons.automirrored.rounded.*` (RTL-safe arrows)
- `org.json.JSONObject` / `JSONArray` for table serialization and backup
- `kotlinx.coroutines.launch` + `withContext(Dispatchers.IO)` in repository
