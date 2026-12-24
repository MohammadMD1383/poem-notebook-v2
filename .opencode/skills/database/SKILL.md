---
name: database
description: "Read this before editing any Room database code: entities, DAOs, queries, migrations, or repository logic. Covers ORM patterns, schema conventions, and known gaps."
---

# Database Reference: Poem Notebook v2

## Schema (v4)
```kotlin
// Room DB: "poetry_notebook_db"
// Migrations are REQUIRED for every schema change: add them to AppDatabase.ALL_MIGRATIONS
// NO fallbackToDestructiveMigration(), not even with (false): the argument only chooses which tables get dropped

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val parentId: Long? = null,       // null = root, indexed
    val orderIndex: Int = 0,          // manual sorting
    val createdAt: Long,
    val updatedAt: Long,
    val color: Int? = null            // index into Accents.keys, null = theme default
)

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val folderId: Long? = null,       // null = root, indexed
    val orderIndex: Int = 0,
    val tags: String = "",            // comma-separated, read and written through Tags
    val createdAt: Long,
    val updatedAt: Long,
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val deletedAt: Long? = null       // null = live, otherwise when it went to the trash
)

@Entity(tableName = "blocks")
data class BlockEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val noteId: Long,                 // indexed
    val type: String,                 // see BlockType
    val content: String,              // plain text, table JSON or image path. Never markup
    val orderIndex: Int,
    val isRtl: Boolean? = null,       // null = auto-detect
    val meta: String? = null,         // code language, caption, first list number, checklist ticks, callout tone
    val alignment: String? = null,    // LEFT, CENTER, RIGHT, null = default
    val spans: String? = null         // inline formatting as JSON, see SpanCodec
)
```

## DAO Conventions
- **Flow for UI**: `getSubFoldersFlow(parentId)`, `getNotesInFolderFlow(folderId)` — reactive queries
- **Suspend for one-shot**: `getFolderById(id)`, `getNoteById(id)`, `getBlocksForNote(noteId)`
- **Batch insert**: `insertBlocks(List<BlockEntity>)` — used for block replacement
- **Single-column updates**: `setTitle`, `setTags`, `setPinned`… Never read a `NoteEntity` and write the whole row back, that undoes changes made in between
- **Live notes only**: every UI query filters `deletedAt IS NULL`
- **Cascade delete**: manual in repository, not via Room `@ForeignKey`

## Repository Layer (`PoetryRepository`)
- Multi-step writes run in `db.withTransaction { }`
- Folder delete has two strategies: `deleteFolderAndTrashNotes` (notes go to the trash) and `deleteFolderAndMoveContentsUp`
- `saveBlocks(noteId, blocks)` — replaces all blocks of a note in one transaction; the ViewModel calls it debounced
- Trashed notes are removed for good after 30 days

## Backup/Restore (`BackupHelper`)
- **Format**: `backup_data.json` plus `media/` in a ZIP. Keys may be added but never renamed or removed, and added keys must be optional when reading: old backups have to stay readable
- **Import**: the archive is read and checked completely before the database is touched. `ImportMode.REPLACE` keeps a safety copy of the current notebook, `ImportMode.MERGE` assigns new IDs
- **Old version (v1)**: `HtmlImporter` turns its HTML files into blocks

## Known Gaps (read carefully before editing)
1. **Migrations are mandatory** — a schema change without a matching `Migration` crashes on upgrade. That is intended, wiping data is not
2. **No `@ForeignKey`** — cascade deletes are manual in repository code
3. **Table data stored as JSON string** in `BlockEntity.content` — not queryable, use `TableCodec`
4. **Tags stored as CSV string** — no join table, use `Tags`
5. **Search reads the whole notebook into memory** (`SearchEngine`), only while the search screen is open

## When Editing Database Code

### Migration Rules (mandatory — no exceptions)
Every schema change **must** follow all four steps or it will corrupt/crash production databases:

1. **Bump `AppDatabase.version`** — increment by 1 for each release; never skip versions.
2. **Write a `Migration(fromVersion, toVersion)`** — use raw SQL (`ALTER TABLE`, `CREATE TABLE`, `CREATE INDEX`, etc.). Never rely on Room auto-migration alone without validating it handles existing data correctly.
3. **Register the migration** — pass it to `Room.databaseBuilder(...).addMigrations(MIGRATION_X_Y)`. Never use `fallbackToDestructiveMigration()` or `fallbackToDestructiveMigrationFrom()`.
4. **Test the migration** — extend `MigrationTest` with a pre-populated v(N-1) database and assert all existing rows survive intact.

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
- `MigrationTest` builds old databases from the exported schemas in `app/schemas`: commit the new JSON file with every version
