# Product Steering: Poem Notebook v2

## Product Purpose

Poem Notebook is a bilingual (Farsi/English) rich note-taking application designed for storing, organizing, and editing poems and literary notes. It replaces the legacy "Lowh-e-Anvar" (v1) with a modern Android-native experience built on Jetpack Compose, offering a block-based WYSIWYG editor, hierarchical folder organization, and full RTL/LTR support.

The app serves as a personal digital notebook — offline-first, privacy-respecting, and portable — where users can preserve their poetry collections, literary excerpts, and creative writing in a structured, searchable format.

## Target Users

### Primary Audience
- **Persian-speaking poetry enthusiasts and writers** who need a dedicated, RTL-native space to store, organize, and revisit poems — both their own creations and curated collections from classical and contemporary poets.

### Secondary Audience
- **Bilingual readers and researchers** who work with Persian and English literary texts and need side-by-side or mixed-direction editing capabilities.
- **Students and academics** studying Persian literature who want a portable, searchable digital notebook for annotations, excerpts, and research notes.

### User Characteristics
- Primarily Android users (min SDK 24, covering ~95% of active devices)
- Comfortable with Farsi/English interface switching
- Value offline access and data ownership (backup/restore via portable ZIP files)
- Appreciate clean, distraction-free writing environments with poetic aesthetics

## Key Features

### Core Editing
- **Block-based WYSIWYG editor** — 14 block types: Paragraph, Couplet, H1-H3, Bullet List, Numbered List, Checklist, Blockquote, Callout, Code Block, Table, Image, Divider
- **Inline formatting** — bold, italic, underline, strikethrough, text color, highlight, link, code
- **Per-block RTL/LTR/alignment controls** — automatic detection of Persian/Arabic characters with manual override
- **Markdown preview mode** — toggle between visual editor and raw markdown code view
- **Inline share/export** — copy as Markdown, copy as plain text, share as text, Markdown file or picture

### Organization
- **Hierarchical folder system** — nested folders with breadcrumb navigation
- **Tag management** — comma-separated tags with autocomplete suggestions from existing tags
- **Move/cuplicate notes** — full file browser with inline folder creation during move operations
- **Trash, pins, favorites, folder colors, sorting** — deleted notes can be restored for 30 days
- **Rename notes and folders** — three-dots action menus for all CRUD operations

### Search
- **Full-text search** across titles, block content, image captions, and tags
- **Regex search support** for advanced pattern matching
- **Multi-filter search** — filter by folder, tag, and block type simultaneously
- **Highlighted results** with contextual snippets

### Data Portability
- **ZIP backup/restore** — preserves folder hierarchy, notes, tags, and media files in an unencrypted ZIP archive
- **Old version migration** — import from Lowh-e-Anvar v1 (HTML-based format, formatting is kept)
- **Markdown import** — create notes directly from `.md` files

### Localization & Theming
- **Bilingual interface** — full Farsi/English translations with device-language auto-detection
- **RTL layout** — entire UI flips direction based on language selection
- **Custom poetic color scheme** — Parchment, Turquoise, Rose and Lapis palettes in light and dark, or wallpaper colors
- **Persian Jalali calendar** — date display with Gregorian/Persian format toggle

### Editor Enhancements
- **Tag autocomplete suggestions** — real-time suggestions from all existing tags across the notebook
- **Table editor** — inline cell editing with add/remove row/column controls
- **Image embedding** — gallery picker with local file storage and caption support
- **Block reordering** — move blocks up/down within a note

### System Features
- **Predictive back gesture** — animated screen transitions with gesture-driven scaling
- **Edge-to-edge display** — modern Android UI with system bar integration
- **Secret data prune** — 7-tap Easter egg on settings title for emergency full data wipe

## Business Objectives

### Immediate Goals
1. **Launch a polished v2.0** that replaces the legacy Lowh-e-Anvar app with a modern Compose-based experience
2. **Maintain offline-first architecture** — no server dependency, all data stored locally in Room database
3. **Preserve data portability** — users must be able to export and restore their entire notebook as a single ZIP file
4. **Ensure backward compatibility** — smooth migration path from v1 format via the old version import feature

### Quality Standards
- **Zero crash tolerance** — defensive coding with exception handling throughout (backup, import, search, editor)
- **Accessibility** — RTL/LTR support, readable typography, clear visual hierarchy
- **Performance** — smooth animations, efficient LazyColumn rendering, no unnecessary recompositions
- **Test coverage** — expand beyond placeholder tests to cover critical paths (backup/restore, search, editor blocks)

### Long-term Vision
1. **Establish as the go-to Persian poetry notebook** on Android — clean, fast, offline-first
2. **Community contribution** — open architecture that welcomes feature additions and bug fixes
3. **Platform expansion** — foundation laid for future iOS/web companion apps via shared data format (ZIP + JSON)
4. **Feature evolution** — potential additions: Cloud sync, collaborative notebooks, poetry collection templates, text-to-speech for poems

### Success Metrics
- User retention rate (monthly active users returning after 30 days)
- Backup/restore success rate (zero data loss incidents)
- App store rating (target: 4.5+ stars)
- Migration completion rate from v1 to v2
- Search accuracy and speed benchmarks

## Design Principles

1. **Poetic aesthetic** — the app should feel like a beautiful, warm notebook, not a sterile productivity tool
2. **Bilingual by default** — every string, every layout direction, every interaction must work in both Farsi and English
3. **Offline-first** — no feature should require an internet connection to function
4. **Data ownership** — users own their data; export is always available, import is always open
5. **Simplicity over complexity** — prefer a clean, focused experience over feature bloat
6. **Defensive by nature** — handle edge cases gracefully; never lose user data silently

## Technical Constraints

- Single-module Android app (no multi-module architecture yet)
- Manual dependency injection (no Hilt/Dagger) — ViewModel instantiates repository directly
- Room database with hand-written migrations, never a destructive fallback
- No Jetpack Navigation — manual screen switching via ViewModel state
- Compose state management via `mutableStateOf` — not StateFlow-based UDF
