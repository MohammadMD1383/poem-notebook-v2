package ir.mmd.androidDev.poemNotebook.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DriveFileMove
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.FileCopy
import androidx.compose.material.icons.rounded.FolderDelete
import androidx.compose.material.icons.rounded.MoveUp
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AssistChip
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingActionButtonMenu
import androidx.compose.material3.FloatingActionButtonMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleFloatingActionButton
import androidx.compose.material3.ToggleFloatingActionButtonDefaults.animateIcon
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import ir.mmd.androidDev.poemNotebook.data.database.FolderEntity
import ir.mmd.androidDev.poemNotebook.data.database.NoteEntity
import ir.mmd.androidDev.poemNotebook.data.model.ExplorerItem
import ir.mmd.androidDev.poemNotebook.ui.components.*
import ir.mmd.androidDev.poemNotebook.ui.theme.Accents
import ir.mmd.androidDev.poemNotebook.ui.theme.LocalDarkTheme
import ir.mmd.androidDev.poemNotebook.ui.translation.Translations
import ir.mmd.androidDev.poemNotebook.ui.utils.dragToReorder
import ir.mmd.androidDev.poemNotebook.ui.utils.readTextDocument
import ir.mmd.androidDev.poemNotebook.ui.utils.rememberDragDropState
import ir.mmd.androidDev.poemNotebook.ui.viewmodel.FolderContents
import ir.mmd.androidDev.poemNotebook.ui.viewmodel.Inspiration
import ir.mmd.androidDev.poemNotebook.ui.viewmodel.PoetryViewModel
import ir.mmd.androidDev.poemNotebook.ui.viewmodel.SortMode
import kotlinx.coroutines.launch

private sealed interface ExplorerDialog {
    data object NewFolder : ExplorerDialog
    data class NoteActions(val note: NoteEntity) : ExplorerDialog
    data class RenameNote(val note: NoteEntity) : ExplorerDialog
    data class MoveNote(val note: NoteEntity) : ExplorerDialog
    data class CopyNote(val note: NoteEntity) : ExplorerDialog
    data class FolderActions(val folder: FolderEntity) : ExplorerDialog
    data class RenameFolder(val folder: FolderEntity) : ExplorerDialog
    data class MoveFolder(val folder: FolderEntity) : ExplorerDialog
    data class DeleteFolder(val folder: FolderEntity) : ExplorerDialog
}

private val ExplorerItem.key: String
    get() = when (this) {
        is ExplorerItem.Folder -> "folder_$id"
        is ExplorerItem.Note -> "note_$id"
    }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExplorerScreen(viewModel: PoetryViewModel, modifier: Modifier = Modifier) {
    val isFarsi = viewModel.isFarsi
    fun tr(key: String) = Translations.get(key, isFarsi)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var dialog by remember { mutableStateOf<ExplorerDialog?>(null) }
    var fabOpen by rememberSaveable { mutableStateOf(false) }
    val contents = viewModel.contents
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    val markdownPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val document = readTextDocument(context, uri)
            if (document != null) viewModel.importMarkdown(document.name, document.text)
            else viewModel.showMessage(tr("file_unreadable"))
        }
    }

    BackHandler(enabled = fabOpen) { fabOpen = false }

    Scaffold(
        modifier = modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .testTag("explorer_screen"),
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            val folder = viewModel.folderStackByBreadcrumbs.lastOrNull()
            LargeFlexibleTopAppBar(
                title = { Text(folder?.name ?: tr("app_name"), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                subtitle = {
                    if (contents.isLoaded) Text(countsLabel(contents.folders.size, contents.notes.size, isFarsi))
                },
                navigationIcon = {
                    if (folder != null) {
                        IconButton(onClick = { viewModel.navigateUp() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr("back"))
                        }
                    }
                },
                actions = {
                    if (folder != null) {
                        IconButton(onClick = { viewModel.openSearch() }) {
                            Icon(Icons.Rounded.Search, contentDescription = tr("search_title"))
                        }
                    }
                    SortMenu(viewModel)
                    IconButton(onClick = { viewModel.navigateToScreen("settings") }, modifier = Modifier.testTag("settings_button")) {
                        Icon(Icons.Rounded.Settings, contentDescription = tr("settings"))
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        snackbarHost = { AppSnackbarHost(viewModel) },
        floatingActionButton = {
            FloatingActionButtonMenu(
                expanded = fabOpen,
                button = {
                    ToggleFloatingActionButton(checked = fabOpen, onCheckedChange = { fabOpen = it }, modifier = Modifier.testTag("fab_menu_trigger")) {
                        val icon = if (checkedProgress > 0.5f) Icons.Rounded.Close else Icons.Rounded.Add
                        Icon(
                            rememberVectorPainter(icon),
                            contentDescription = tr(if (fabOpen) "close" else "create"),
                            modifier = Modifier.animateIcon({ checkedProgress })
                        )
                    }
                }
            ) {
                FloatingActionButtonMenuItem(
                    onClick = {
                        fabOpen = false
                        viewModel.createNote()
                    },
                    icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    text = { Text(tr("new_note")) },
                    modifier = Modifier.testTag("new_note_fab")
                )
                FloatingActionButtonMenuItem(
                    onClick = {
                        fabOpen = false
                        dialog = ExplorerDialog.NewFolder
                    },
                    icon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null) },
                    text = { Text(tr("new_folder")) },
                    modifier = Modifier.testTag("new_folder_fab")
                )
                FloatingActionButtonMenuItem(
                    onClick = {
                        fabOpen = false
                        markdownPicker.launch(arrayOf("text/*", "application/octet-stream"))
                    },
                    icon = { Icon(Icons.Rounded.UploadFile, contentDescription = null) },
                    text = { Text(tr("import_markdown")) }
                )
            }
        }
    ) { padding ->
        val motion = MaterialTheme.motionScheme
        AnimatedContent(
            targetState = contents,
            contentKey = { it.folderId to it.isLoaded },
            transitionSpec = {
                (fadeIn(motion.defaultEffectsSpec()) + scaleIn(motion.defaultSpatialSpec(), initialScale = 0.97f))
                    .togetherWith(fadeOut(motion.fastEffectsSpec()))
            },
            label = "folder"
        ) { shown ->
            if (shown.isLoaded) FolderList(viewModel, shown, padding, onDialog = { dialog = it })
            else Box(Modifier.fillMaxSize())
        }
    }

    ExplorerDialogs(viewModel, dialog, onDialog = { dialog = it })
}

@Composable
private fun SortMenu(viewModel: PoetryViewModel) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { open = true }, modifier = Modifier.testTag("sort_button")) {
            Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = Translations.get("sort", viewModel.isFarsi))
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.large) {
            SortMode.ALL.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(Translations.get("sort_$mode", viewModel.isFarsi)) },
                    trailingIcon = { if (viewModel.sortMode == mode) Icon(Icons.Rounded.Check, contentDescription = null) },
                    onClick = {
                        viewModel.changeSortMode(mode)
                        open = false
                    }
                )
            }
        }
    }
}

@Composable
private fun FolderList(viewModel: PoetryViewModel, contents: FolderContents, padding: PaddingValues, onDialog: (ExplorerDialog) -> Unit) {
    val isFarsi = viewModel.isFarsi
    val counts by viewModel.folderCounts.collectAsState()
    val listState = rememberLazyListState()
    val isRoot = contents.folderId == null
    // While dragging, the list follows the finger here. The database only learns the final order
    var items by remember(contents, viewModel.sortMode) { mutableStateOf(viewModel.arrange(contents)) }
    fun find(key: Any) = items.firstOrNull { it.key == key }
    fun isPinned(item: ExplorerItem?) = item is ExplorerItem.Note && item.note.isPinned

    val drag = rememberDragDropState(
        listState = listState,
        canPick = { find(it) != null },
        canMove = { from, to ->
            viewModel.sortMode == SortMode.MANUAL && find(to) != null && isPinned(find(from)) == isPinned(find(to))
        },
        onMove = { from, to ->
            items = items.toMutableList().apply {
                val target = indexOfFirst { it.key == to }
                add(target, removeAt(indexOfFirst { it.key == from }))
            }
        },
        onDrop = { key, moved ->
            if (moved) viewModel.saveOrder(items)
            else when (val item = find(key)) {
                is ExplorerItem.Folder -> onDialog(ExplorerDialog.FolderActions(item.folder))
                is ExplorerItem.Note -> onDialog(ExplorerDialog.NoteActions(item.note))
                null -> Unit
            }
        }
    )

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .dragToReorder(drag),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = padding.calculateTopPadding(),
                bottom = padding.calculateBottomPadding() + 104.dp
            )
        ) {
            if (isRoot) {
                item(key = "search") { SearchPill(viewModel, Modifier.padding(bottom = 12.dp)) }
                item(key = "shortcuts") { Shortcuts(viewModel, Modifier.padding(bottom = 12.dp)) }
                viewModel.inspiration?.let { inspiration ->
                    item(key = "inspiration") { InspirationCard(viewModel, inspiration, Modifier.padding(bottom = 16.dp)) }
                }
            } else {
                item(key = "breadcrumbs") { Breadcrumbs(viewModel, Modifier.padding(bottom = 8.dp)) }
            }

            if (contents.isEmpty) {
                item(key = "empty") {
                    EmptyState(
                        icon = Icons.Rounded.AutoStories,
                        title = Translations.get(if (isRoot) "empty_notebook_title" else "empty_folder_title", isFarsi),
                        message = Translations.get("empty_folder_placeholder", isFarsi),
                        modifier = Modifier.animateItem()
                    )
                }
            }

            itemsIndexed(items, key = { _, item -> item.key }) { index, item ->
                val isDragged = drag.draggedKey == item.key
                val lift by animateFloatAsState(if (isDragged) 1f else 0f, MaterialTheme.motionScheme.fastSpatialSpec(), label = "lift")
                val shape = if (isDragged) RoundedCornerShape(24.dp) else segmentShape(index == 0, index == items.lastIndex)
                val itemModifier = Modifier
                    .zIndex(if (isDragged) 1f else 0f)
                    .then(if (isDragged) Modifier else Modifier.animateItem())
                    .graphicsLayer {
                        translationY = drag.offsetFor(item.key)
                        scaleX = 1f + 0.02f * lift
                        scaleY = 1f + 0.02f * lift
                        shadowElevation = 12.dp.toPx() * lift
                        this.shape = shape
                    }
                Box(Modifier.padding(bottom = 2.dp)) {
                    when (item) {
                        is ExplorerItem.Folder -> FolderCard(
                            folder = item.folder,
                            subFolders = counts.folders[item.id] ?: 0,
                            notes = counts.notes[item.id] ?: 0,
                            isFarsi = isFarsi,
                            shape = shape,
                            onClick = { viewModel.navigateIntoFolder(item.folder) },
                            onMenuClick = { onDialog(ExplorerDialog.FolderActions(item.folder)) },
                            modifier = itemModifier
                        )

                        is ExplorerItem.Note -> NoteCard(
                            note = item.note,
                            preview = contents.previews[item.id].orEmpty(),
                            date = viewModel.formatNoteDate(item.note.updatedAt),
                            isFarsi = isFarsi,
                            shape = shape,
                            onClick = { viewModel.openNoteForEditing(item.id) },
                            onMenuClick = { onDialog(ExplorerDialog.NoteActions(item.note)) },
                            onTagClick = { viewModel.openSearch(tag = it) },
                            modifier = itemModifier.noteBounds(item.id)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchPill(viewModel: PoetryViewModel, modifier: Modifier = Modifier) {
    Surface(
        onClick = { viewModel.openSearch() },
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier
            .fillMaxWidth()
            .testTag("search_button")
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = 56.dp)
                .padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                Translations.get("search_hint", viewModel.isFarsi),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun Shortcuts(viewModel: PoetryViewModel, modifier: Modifier = Modifier) {
    val isFarsi = viewModel.isFarsi
    val tags by viewModel.allTagsFlow.collectAsState()
    LazyRow(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            AssistChip(
                onClick = { viewModel.openSearch(favoritesOnly = true) },
                label = { Text(Translations.get("favorites", isFarsi)) },
                leadingIcon = { Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("favorites_chip")
            )
        }
        items(tags.take(20)) { tag ->
            AssistChip(
                onClick = { viewModel.openSearch(tag = tag) },
                label = { Text(tag, maxLines = 1) },
                leadingIcon = { Icon(Icons.Rounded.Tag, contentDescription = null, modifier = Modifier.size(18.dp)) }
            )
        }
        item {
            AssistChip(
                onClick = { viewModel.navigateToScreen("trash") },
                label = { Text(Translations.get("trash", isFarsi)) },
                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("trash_chip")
            )
        }
    }
}

@Composable
private fun InspirationCard(viewModel: PoetryViewModel, inspiration: Inspiration, modifier: Modifier = Modifier) {
    val isFarsi = viewModel.isFarsi
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = { viewModel.openNoteForEditing(inspiration.noteId) },
        shape = RoundedCornerShape(32.dp),
        color = colors.tertiaryContainer,
        contentColor = colors.onTertiaryContainer,
        modifier = modifier
            .fillMaxWidth()
            .testTag("inspiration_card")
    ) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 20.dp).animateContentSize()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(Translations.get("inspiration", isFarsi), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                IconButton(onClick = { viewModel.shuffleInspiration() }) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = Translations.get("another", isFarsi))
                }
            }
            Text(
                inspiration.lines,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = viewModel.readerFont.family,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.Normal,
                    lineHeight = MaterialTheme.typography.bodyLarge.fontSize * viewModel.readerFont.lineHeight
                ).forUserText(),
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
            if (inspiration.title.isNotBlank()) {
                Text(
                    inspiration.title,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                )
            }
        }
    }
}

@Composable
private fun ExplorerDialogs(viewModel: PoetryViewModel, dialog: ExplorerDialog?, onDialog: (ExplorerDialog?) -> Unit) {
    val isFarsi = viewModel.isFarsi
    fun tr(key: String) = Translations.get(key, isFarsi)
    val dismiss = { onDialog(null) }

    when (dialog) {
        null -> Unit

        ExplorerDialog.NewFolder -> TextInputDialog(
            title = tr("new_folder"), label = tr("folder_name"), confirm = tr("create"), isFarsi = isFarsi, tag = "folder_name",
            onConfirm = { viewModel.createFolder(it) }, onDismiss = dismiss
        )

        is ExplorerDialog.NoteActions -> {
            val note = dialog.note
            ActionSheet(
                title = note.title.ifBlank { tr("untitled") },
                onDismiss = dismiss,
                actions = listOf(
                    SheetAction(Icons.Rounded.Edit, tr("edit_note")) { viewModel.openNoteForEditing(note.id, edit = true) },
                    SheetAction(Icons.Rounded.PushPin, tr(if (note.isPinned) "unpin" else "pin"), "action_pin") { viewModel.togglePinned(note) },
                    SheetAction(
                        if (note.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        tr(if (note.isFavorite) "remove_favorite" else "add_favorite"), "action_favorite"
                    ) { viewModel.toggleFavorite(note) },
                    SheetAction(Icons.Rounded.DriveFileRenameOutline, tr("rename"), "action_rename") { onDialog(ExplorerDialog.RenameNote(note)) },
                    SheetAction(Icons.AutoMirrored.Rounded.DriveFileMove, tr("move"), "action_move") { onDialog(ExplorerDialog.MoveNote(note)) },
                    SheetAction(Icons.Rounded.ContentCopy, tr("duplicate"), "action_duplicate") { viewModel.duplicateNote(note) },
                    SheetAction(Icons.Rounded.FileCopy, tr("copy_to_folder")) { onDialog(ExplorerDialog.CopyNote(note)) },
                    SheetAction(Icons.Rounded.Delete, tr("move_to_trash"), "action_delete", destructive = true) { viewModel.trashNote(note.id) }
                )
            )
        }

        is ExplorerDialog.RenameNote -> TextInputDialog(
            title = tr("rename"), label = tr("note_title"), confirm = tr("save"), isFarsi = isFarsi, tag = "rename_note", initial = dialog.note.title,
            onConfirm = { viewModel.renameNote(dialog.note.id, it) }, onDismiss = dismiss
        )

        is ExplorerDialog.MoveNote -> FolderPickerSheet(
            viewModel, tr("select_target_folder"), tr("move_here"), dialog.note.folderId,
            onPick = { viewModel.moveNote(dialog.note.id, it) }, onDismiss = dismiss
        )

        is ExplorerDialog.CopyNote -> FolderPickerSheet(
            viewModel, tr("select_target_folder"), tr("copy_here"), dialog.note.folderId,
            onPick = { viewModel.duplicateNote(dialog.note, it) }, onDismiss = dismiss
        )

        is ExplorerDialog.FolderActions -> {
            val folder = dialog.folder
            var color by remember(folder.id) { mutableStateOf(folder.color) }
            ActionSheet(
                title = folder.name,
                onDismiss = dismiss,
                actions = listOf(
                    SheetAction(Icons.Rounded.DriveFileRenameOutline, tr("rename"), "action_rename") { onDialog(ExplorerDialog.RenameFolder(folder)) },
                    SheetAction(Icons.AutoMirrored.Rounded.DriveFileMove, tr("move"), "action_move") { onDialog(ExplorerDialog.MoveFolder(folder)) },
                    SheetAction(Icons.Rounded.Delete, tr("delete"), "action_delete", destructive = true) { onDialog(ExplorerDialog.DeleteFolder(folder)) }
                ),
                header = {
                    val dark = LocalDarkTheme.current
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(horizontal = 8.dp).padding(bottom = 16.dp)) {
                        item {
                            ColorDot(MaterialTheme.colorScheme.primaryContainer, color == null, tr("color_default"), onClick = {
                                color = null
                                viewModel.setFolderColor(folder.id, null)
                            })
                        }
                        items(Accents.keys.size) { i ->
                            ColorDot(Accents.container(Accents.keys[i], dark), color == i, tr("color_${Accents.keys[i]}"), onClick = {
                                color = i
                                viewModel.setFolderColor(folder.id, i)
                            })
                        }
                    }
                }
            )
        }

        is ExplorerDialog.RenameFolder -> TextInputDialog(
            title = tr("rename"), label = tr("folder_name"), confirm = tr("save"), isFarsi = isFarsi, tag = "rename_folder", initial = dialog.folder.name,
            onConfirm = { viewModel.renameFolder(dialog.folder.id, it) }, onDismiss = dismiss
        )

        is ExplorerDialog.MoveFolder -> FolderPickerSheet(
            viewModel, tr("select_target_folder"), tr("move_here"), dialog.folder.parentId,
            onPick = { viewModel.moveFolder(dialog.folder.id, it) }, onDismiss = dismiss, hiddenFolderId = dialog.folder.id
        )

        is ExplorerDialog.DeleteFolder -> {
            val counts by viewModel.folderCounts.collectAsState()
            val id = dialog.folder.id
            val hasContent = (counts.folders[id] ?: 0) + (counts.notes[id] ?: 0) > 0
            if (hasContent) {
                ActionSheet(
                    title = tr("delete_folder_title"),
                    onDismiss = dismiss,
                    header = {
                        Text(
                            tr("delete_folder_prompt"),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp).padding(bottom = 16.dp)
                        )
                    },
                    actions = listOf(
                        SheetAction(Icons.Rounded.MoveUp, tr("delete_folder_move_up"), "delete_move_up") { viewModel.deleteFolderMoveContentsUp(id) },
                        SheetAction(Icons.Rounded.FolderDelete, tr("delete_folder_cascade"), "delete_cascade", destructive = true) { viewModel.deleteFolderCascade(id) }
                    )
                )
            } else {
                ConfirmDialog(
                    title = tr("delete_folder_title"), message = tr("delete_empty_folder"), confirm = tr("delete"), isFarsi = isFarsi,
                    onConfirm = { viewModel.deleteFolderCascade(id) }, onDismiss = dismiss
                )
            }
        }
    }
}
