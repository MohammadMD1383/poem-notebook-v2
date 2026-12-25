# Coding Standards: Poem Notebook v2

## Naming
- **Files**: PascalCase matching primary class (`PoetryViewModel.kt`, `Entities.kt`)
- **Functions**: camelCase (`loadCurrentFolderContents`, `saveBlocks`)
- **Variables**: camelCase (`activeScreen`, `isEditable`)
- **Room entities**: `FooEntity`, table names lowercase plural (`folders`, `notes`, `blocks`)
- **Block types**: UPPER_SNAKE constants as strings (`"PARAGRAPH"`, `"H1"`, `"BLOCKQUOTE"`)
- **Test tags**: snake_case (`"explorer_screen"`, `"folder_item_${id}"`)

## Formatting
- **No enforced formatter** — manual style
- **Indent**: 4 spaces
- **Trailing commas**: used in multi-line parameter lists
- **Import order**: Android first, then Compose, then project — not strictly enforced

## Comments
- Minimal inline comments, mostly `// --- Section ---` dividers
- `@Suppress("unused")` for intentional unused code kept for future use
- Short KDoc where intent or a constraint is not obvious from the name
- Code is self-documenting by naming; comments explain intent or non-obvious logic

## Code Review
- **Release CI** via GitHub Actions (`.github/workflows/release.yml`): runs unit tests, builds minified release APK, signs with `apksigner`, and publishes tagged `v*` releases with `SHA256SUMS.txt`
- **Defensive coding**: all `catch` blocks swallow exceptions with `e.printStackTrace()` or silent ignore
- **No TODO convention** — comments are sparse and direct
- **State management**: `mutableStateOf` with `private set` is the standard pattern
