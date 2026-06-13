---
name: database
description: "Read this before editing any Room database code: entities, DAOs, queries, migrations, or repository logic. Covers ORM patterns, schema conventions, and known gaps."
---

# Database Reference: Poem Notebook v2

## Schema (v2)
```kotlin
// Room DB: "poetry_notebook_db"
// fallbackToDestructiveMigration(false) — migrations are REQUIRED for every schema change
// addMigrations(...) must be provided in AppDatabase.Builder — NO destructive fallback allowed

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val parentId: Long? = null,       // null = root
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val folderId: Long? = null,       // null = root
    val tags: String = "",            // comma-separated
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "blocks")
data class BlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long,
    val type: String,                 // PARAGRAPH, H1-H3, BULLET_LIST, NUMBER_LIST, BLOCKQUOTE, CODE, TABLE, IMAGE, DIVIDER
    val content: String,
    val orderIndex: Int,
    val isRtl: Boolean? = null,       // null = auto-detect
    val meta: String? = null,         // code lang, image caption, table JSON
    val alignment: String? = null     // LEFT, CENTER, RIGHT, null = default
)
```

## DAO Conventions
- **Flow for UI**: `getSubFoldersFlow(parentId)`, `getNotesInFolderFlow(folderId)` — reactive queries
- **Suspend for one-shot**: `getFolderById(id)`, `getNoteById(id)`, `getBlocksForNote(noteId)`
- **Batch insert**: `insertBlocks(List<BlockEntity>)` — used for block replacement
- **Cascade delete**: manual in repository, not via Room `@ForeignKey`

## Repository Layer (`PoetryRepository`)
- All DB calls wrapped in `withContext(Dispatchers.IO)`
- Folder delete has two strategies:
  - `deleteFolderAndCascade` — recursive delete of subfolders, notes, blocks
  - `deleteFolderAndMoveContentsUp` — reparent children to parent folder
- `saveBlocks(noteId, blocks)` — deletes all existing blocks, re-inserts with clean `orderIndex`
- `duplicateNote` / `duplicateNoteToFolder` — copies note + all blocks, appends "(کپی)"

## Backup/Restore (`BackupHelper`)
- **Export**: traverses folder tree via `getSubFolders(parentId)`, serializes to JSON + ZIP
- **Import (v2)**: `db.clearAllTables()` then re-inserts with original IDs (REPLACE strategy)
- **Import (v1)**: reads HTML files, converts to markdown, parses to blocks — `clearAllTables()` first
- All import paths start with `db.clearAllTables()` — destructive restore

## Known Gaps (read carefully before editing)
1. **Migrations are mandatory** — `fallbackToDestructiveMigration(false)` is intentional; any schema change without a matching `Migration` object will crash on upgrade. Never remove or bypass this. Write and register a migration for every schema change, no exceptions.
2. **No `@ForeignKey`** — cascade deletes are manual in repository code
3. **No index on `blocks.noteId`** — queries work but not optimized for large datasets
4. **No index on `notes.folderId`** or `folders.parentId` — same issue
5. **`saveBlocks` is delete-all + re-insert** — not incremental, potential perf issue for large notes
6. **Table data stored as JSON string** in `BlockEntity.content` — not queryable
7. **Tags stored as CSV string** — no join table, search is string-matching only
8. **Backup uses `REPLACE` conflict strategy** — imports overwrite existing rows with same ID

## When Editing Database Code

### Migration Rules (mandatory — no exceptions)
Every schema change **must** follow all four steps or it will corrupt/crash production databases:

1. **Bump `AppDatabase.version`** — increment by 1 for each release; never skip versions.
2. **Write a `Migration(fromVersion, toVersion)`** — use raw SQL (`ALTER TABLE`, `CREATE TABLE`, `CREATE INDEX`, etc.). Never rely on Room auto-migration alone without validating it handles existing data correctly.
3. **Register the migration** — pass it to `Room.databaseBuilder(...).addMigrations(MIGRATION_X_Y)`. Never use `fallbackToDestructiveMigration()` or `fallbackToDestructiveMigrationFrom()`.
4. **Test the migration** — use `MigrationTestHelper` with a pre-populated v(N-1) database and assert all existing rows survive intact.

**Non-destructive SQL patterns:**
```sql
-- Adding a column (safe):
ALTER TABLE notes ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0;

-- Renaming a column (SQLite ≥ 3.25, API 29+; use a table copy for older):
ALTER TABLE notes RENAME COLUMN oldName TO newName;

-- Adding a new table:
CREATE TABLE IF NOT EXISTS bookmarks (...);

-- Adding an index (non-breaking):
CREATE INDEX IF NOT EXISTS index_blocks_noteId ON blocks(noteId);
```

**Forbidden patterns:**
- `fallbackToDestructiveMigration()` — wipes user data, never acceptable
- Dropping a column without migrating its data elsewhere first
- Changing a column type without a table-copy migration
- Bumping `version` without a corresponding `Migration` object

### Other Editing Guidelines
- Room DAOs must be `abstract` interfaces or classes
- Use `@Query` for custom SQL; `@Insert(onConflict = REPLACE)` is standard here
- Test with Robolectric (`@Config(sdk = [36])`) — database tests need `ApplicationProvider`
- For `MigrationTestHelper`, use `androidx.room:room-testing` and provide schema export directory (`exportSchema = true` in `@Database`)
