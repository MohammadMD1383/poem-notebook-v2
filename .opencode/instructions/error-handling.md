# Error Handling: Poem Notebook v2

## Pattern
```kotlin
try {
    // operation
} catch (e: Exception) {
    e.printStackTrace()
    null  // or false
}
```
No custom exceptions. No error propagation to UI state. Failures are silent to the user.

## Where Errors Occur

| Area | Strategy |
|---|---|
| **BackupHelper** (export/import) | Returns `File?` or `Boolean`; `catch` swallows, prints stack trace |
| **Repository** | `withContext(Dispatchers.IO)` — exceptions propagate to `viewModelScope` coroutine |
| **ViewModel** | `viewModelScope.launch` — unhandled exceptions crash or log silently |
| **Room DAOs** | Suspend functions — Room throws on constraint violations |
| **Image copy** | Silent `catch` — file write failures ignored |
| **Search regex** | Invalid regex falls back to plain `contains` matching |

## User-Facing Messages
- **Backup/restore**: Toast with translated success/failure string via `Translations.get()`
- **No error details** shown — only "success" or "failed" binary feedback
- **Prune dialog**: requires typing "DELETE" to confirm — prevents accidental data loss, not error handling

## Logging
- `e.printStackTrace()` only — no Timber, no structured logging
- No crash reporting (Firebase Crashlytics absent)

## Known Gaps
- No retry mechanisms
- No error state in UI (no error screens, no snackbars with actions)
- `pruneAllData` uses `onComplete: (Boolean) -> Unit` callback — no error differentiation
- `fallbackToDestructiveMigration(false)` means schema mismatch = crash
