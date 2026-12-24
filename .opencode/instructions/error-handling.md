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
| **Image copy** | Returns `null`, the editor shows a message |
| **Search regex** | Invalid regex shows a hint and no results |

## User-Facing Messages
- **All messages**: snackbar through `viewModel.showMessage(text, actionLabel) { action }`, translated via `Translations.get()`
- **No error details** shown — only "success" or "failed" binary feedback
- **Prune dialog**: requires typing "DELETE" to confirm — prevents accidental data loss, not error handling

## Logging
- `e.printStackTrace()` only — no Timber, no structured logging
- No crash reporting (Firebase Crashlytics absent)

## Known Gaps
- No retry mechanisms
- A missing migration crashes at start on purpose, instead of wiping the notebook
