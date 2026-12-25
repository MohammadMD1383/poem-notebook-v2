package ir.mmd.androidDev.poemNotebook.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import ir.mmd.androidDev.poemNotebook.data.database.NoteEntity
import ir.mmd.androidDev.poemNotebook.data.model.BlockType
import ir.mmd.androidDev.poemNotebook.data.richtext.InlineStyle
import ir.mmd.androidDev.poemNotebook.data.utils.DateUtils
import ir.mmd.androidDev.poemNotebook.data.utils.MediaFiles
import ir.mmd.androidDev.poemNotebook.data.utils.Tags
import ir.mmd.androidDev.poemNotebook.data.utils.TextNormalizer
import ir.mmd.androidDev.poemNotebook.ui.components.*
import ir.mmd.androidDev.poemNotebook.ui.editor.BlockContext
import ir.mmd.androidDev.poemNotebook.ui.editor.BlockView
import ir.mmd.androidDev.poemNotebook.ui.editor.EditorBlock
import ir.mmd.androidDev.poemNotebook.ui.editor.EditorToolbar
import ir.mmd.androidDev.poemNotebook.ui.editor.NoteEditor
import ir.mmd.androidDev.poemNotebook.ui.editor.RichColors
import ir.mmd.androidDev.poemNotebook.ui.editor.ShareImageSheet
import ir.mmd.androidDev.poemNotebook.ui.theme.LocalDarkTheme
import ir.mmd.androidDev.poemNotebook.ui.translation.Translations
import ir.mmd.androidDev.poemNotebook.ui.utils.copyText
import ir.mmd.androidDev.poemNotebook.ui.utils.shareDir
import ir.mmd.androidDev.poemNotebook.ui.utils.shareFile
import ir.mmd.androidDev.poemNotebook.ui.utils.shareText
import ir.mmd.androidDev.poemNotebook.ui.viewmodel.PoetryViewModel
import kotlinx.coroutines.launch
import java.io.File

private enum class EditorSheet { SHARE, SHARE_IMAGE, READER, MORE, TAGS, LINK }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(viewModel: PoetryViewModel, modifier: Modifier = Modifier) {
    val note = viewModel.activeNote ?: return
    val isFarsi = viewModel.isFarsi
    fun tr(key: String) = Translations.get(key, isFarsi)
    val editor = viewModel.editor
    val isEditing = viewModel.isEditing
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val listState = rememberLazyListState()
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior(listState)
    var sheet by remember { mutableStateOf<EditorSheet?>(null) }
    var openImage by remember { mutableStateOf<EditorBlock?>(null) }

    val dark = LocalDarkTheme.current
    val scheme = MaterialTheme.colorScheme
    val richColors = remember(dark, scheme) { RichColors(dark, scheme.primary, scheme.surfaceContainerHighest) }
    val blockContext = remember(editor, isEditing, isFarsi, viewModel.readerFont, viewModel.readerScale, richColors) {
        BlockContext(editor, isEditing, isFarsi, viewModel.readerFont, viewModel.readerScale, richColors) { openImage = it }
    }

    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val path = MediaFiles.importImage(context, uri)
            if (path != null) editor.insertBlock(BlockType.IMAGE, path) else viewModel.showMessage(tr("file_unreadable"))
        }
    }

    // The first Back only finishes editing, like the check mark does
    BackHandler(enabled = isEditing && !editor.isEmpty) {
        focusManager.clearFocus()
        viewModel.stopEditing()
    }

    // A block outside of the visible part is not composed yet, so it has to be scrolled to before it can take the cursor
    val request = editor.focusRequest
    LaunchedEffect(request?.token) {
        val index = editor.blocks.indexOfFirst { it.uid == request?.uid }
        if (index >= 0 && listState.layoutInfo.visibleItemsInfo.none { it.key == request?.uid }) listState.animateScrollToItem(index + 1)
    }

    Scaffold(
        modifier = modifier
            .noteBounds(note.id)
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .testTag("editor_screen"),
        containerColor = scheme.surface,
        contentWindowInsets = WindowInsets.navigationBars.union(WindowInsets.ime),
        snackbarHost = { AppSnackbarHost(viewModel) },
        topBar = {
            TopAppBar(
                title = {
                    val showTitle by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
                    AnimatedVisibility(showTitle, enter = fadeIn(), exit = fadeOut()) {
                        Text(note.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr("back"))
                    }
                },
                actions = {
                    if (isEditing) {
                        IconButton(onClick = { editor.undo() }, enabled = editor.canUndo, modifier = Modifier.testTag("undo_btn")) {
                            Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = tr("undo"))
                        }
                        IconButton(onClick = { editor.redo() }, enabled = editor.canRedo, modifier = Modifier.testTag("redo_btn")) {
                            Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = tr("redo"))
                        }
                        FilledIconButton(
                            onClick = {
                                focusManager.clearFocus()
                                viewModel.stopEditing()
                            },
                            modifier = Modifier.testTag("edit_toggle_btn")
                        ) { Icon(Icons.Rounded.Check, contentDescription = tr("done")) }
                    } else {
                        IconButton(onClick = { viewModel.toggleFavorite(note) }, modifier = Modifier.testTag("favorite_btn")) {
                            Icon(
                                if (note.isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = tr(if (note.isFavorite) "remove_favorite" else "add_favorite"),
                                tint = if (note.isFavorite) scheme.primary else scheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { sheet = EditorSheet.READER }, modifier = Modifier.testTag("reader_btn")) {
                            Icon(Icons.Rounded.TextFields, contentDescription = tr("reading"))
                        }
                        IconButton(onClick = { sheet = EditorSheet.SHARE }, modifier = Modifier.testTag("share_btn")) {
                            Icon(Icons.Rounded.Share, contentDescription = tr("share"))
                        }
                        IconButton(onClick = { sheet = EditorSheet.MORE }, modifier = Modifier.testTag("more_btn")) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = tr("more_options"))
                        }
                    }
                },
                scrollBehavior = scrollBehavior
            )
        },
        floatingActionButton = {
            AnimatedVisibility(!isEditing, enter = scaleIn(MaterialTheme.motionScheme.defaultSpatialSpec()) + fadeIn(), exit = scaleOut() + fadeOut()) {
                ExtendedFloatingActionButton(
                    onClick = {
                        viewModel.startEditing()
                        if (editor.isEmpty) editor.focusEnd()
                    },
                    icon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                    text = { Text(tr("edit")) },
                    expanded = !listState.canScrollBackward,
                    modifier = Modifier.testTag("edit_fab")
                )
            }
        },
        bottomBar = {
            if (isEditing) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime))
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EditorToolbar(
                        editor = editor,
                        isFarsi = isFarsi,
                        onInsertImage = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        onEditLink = { sheet = EditorSheet.LINK },
                        modifier = Modifier.widthIn(max = 720.dp)
                    )
                }
            }
        }
    ) { padding ->
        Crossfade(viewModel.isRawMarkdownPreview, label = "markdown") { showMarkdown ->
            if (showMarkdown) {
                MarkdownView(viewModel, padding)
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .widthIn(max = 720.dp)
                            .fillMaxSize()
                            .testTag("note_content"),
                        contentPadding = PaddingValues(
                            start = 20.dp,
                            end = 20.dp,
                            top = padding.calculateTopPadding(),
                            bottom = padding.calculateBottomPadding() + 24.dp
                        )
                    ) {
                        item(key = "header") { NoteHeader(viewModel, note, onEditTags = { sheet = EditorSheet.TAGS }) }
                        itemsIndexed(editor.blocks, key = { _, block -> block.uid }) { index, block ->
                            val previous = editor.blocks.getOrNull(index - 1)
                            // Couplets of one poem stand closer together than separate blocks
                            val gap = if (previous?.type == BlockType.VERSE && block.type == BlockType.VERSE) 4.dp else 14.dp
                            BlockView(
                                blockContext, block, index,
                                Modifier
                                    .padding(top = gap)
                                    .animateItem()
                            )
                        }
                        item(key = "end") {
                            // The empty space below the text belongs to it: a tap there continues writing
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(if (isEditing) 240.dp else 96.dp)
                                    .clickable(enabled = isEditing, interactionSource = null, indication = null) { editor.focusEnd() }
                                    .testTag("note_end")
                            )
                        }
                    }
                }
            }
        }
    }

    EditorSheets(viewModel, note, editor, blockContext, sheet) { sheet = it }
    openImage?.let { block -> ImageViewer(block) { openImage = null } }
}

@Composable
private fun NoteHeader(viewModel: PoetryViewModel, note: NoteEntity, onEditTags: () -> Unit) {
    val isFarsi = viewModel.isFarsi
    fun tr(key: String) = Translations.get(key, isFarsi)
    val editor = viewModel.editor
    val colors = MaterialTheme.colorScheme
    val titleStyle = MaterialTheme.typography.headlineLarge.copy(
        color = colors.onSurface,
        fontFamily = viewModel.readerFont.family,
        lineHeight = MaterialTheme.typography.headlineLarge.fontSize * viewModel.readerFont.lineHeight * 0.85f
    ).forUserText()
    val focus = remember { FocusRequester() }

    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (viewModel.isEditing) {
            BasicTextField(
                value = note.title,
                onValueChange = { viewModel.renameNoteActive(it.replace("\n", " ")) },
                textStyle = titleStyle,
                cursorBrush = SolidColor(colors.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = {
                    editor.blocks.firstOrNull()?.takeIf { BlockType.isText(it.type) }
                        ?.let { editor.requestFocus(it.uid, androidx.compose.ui.text.TextRange.Zero) } ?: editor.focusEnd()
                }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focus)
                    .testTag("editor_note_title"),
                decorationBox = { field ->
                    Box {
                        if (note.title.isEmpty()) Text(tr("note_title"), style = titleStyle, color = colors.onSurfaceVariant.copy(alpha = 0.6f))
                        field()
                    }
                }
            )
            // A new note starts with its title
            LaunchedEffect(note.id) { if (note.title.isEmpty() && editor.isEmpty) focus.requestFocus() }
        } else {
            SelectionContainer {
                Text(
                    note.title.ifBlank { tr("untitled") },
                    style = titleStyle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_note_title")
                )
            }
        }

        val text = editor.blocks.filter { BlockType.isText(it.type) }.joinToString("\n") { it.text }
        val stats = remember(text) { text.split(Regex("\\s+")).count { it.isNotBlank() } to text.lines().count { it.isNotBlank() } }
        val counts = listOf(stats.second to "line", stats.first to "word").filter { it.first > 0 }
            .map { (count, unit) -> "$count " + tr(if (count == 1) "${unit}_one" else "${unit}_many") }
        Text(
            (listOf(viewModel.formatNoteDate(note.updatedAt)) + counts.map { DateUtils.localizeDigits(it, isFarsi) }).joinToString("  ·  "),
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant
        )

        val tags = Tags.parse(note.tags)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.testTag("note_tags")) {
            tags.forEach { tag ->
                AssistChip(onClick = { if (viewModel.isEditing) onEditTags() else viewModel.openSearch(tag = tag) }, label = { Text("#$tag") })
            }
            if (viewModel.isEditing || tags.isEmpty()) {
                AssistChip(
                    onClick = onEditTags,
                    label = { Text(tr("add_tag")) },
                    leadingIcon = { Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("add_tag_chip")
                )
            }
        }
    }
}

@Composable
private fun MarkdownView(viewModel: PoetryViewModel, padding: PaddingValues) {
    val isFarsi = viewModel.isFarsi
    val context = LocalContext.current
    val markdown = viewModel.getAsMarkdownString()
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = padding.calculateTopPadding() + 8.dp, bottom = padding.calculateBottomPadding() + 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilledTonalButton(onClick = {
                    copyText(context, markdown)
                    viewModel.showMessage(Translations.get("copied_to_clipboard", isFarsi))
                }) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text(Translations.get("copy", isFarsi))
                }
                FilledTonalButton(onClick = { viewModel.isRawMarkdownPreview = false }) { Text(Translations.get("close", isFarsi)) }
            }
        }
        item {
            SelectionContainer {
                Text(
                    markdown,
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace, textDirection = TextDirection.Content),
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(20.dp))
                        .padding(20.dp)
                )
            }
        }
    }
}

@Composable
private fun EditorSheets(
    viewModel: PoetryViewModel,
    note: NoteEntity,
    editor: NoteEditor,
    blockContext: BlockContext,
    sheet: EditorSheet?,
    onSheet: (EditorSheet?) -> Unit
) {
    val isFarsi = viewModel.isFarsi
    fun tr(key: String) = Translations.get(key, isFarsi)
    val context = LocalContext.current
    val dismiss = { onSheet(null) }
    fun copy(text: String) {
        copyText(context, text)
        viewModel.showMessage(tr("copied_to_clipboard"))
    }

    when (sheet) {
        null -> Unit

        EditorSheet.SHARE -> ActionSheet(
            title = tr("share"), onDismiss = dismiss,
            actions = listOf(
                SheetAction(Icons.Rounded.Image, tr("share_image"), "share_image") { onSheet(EditorSheet.SHARE_IMAGE) },
                SheetAction(Icons.Rounded.Share, tr("share_text"), "share_text") { shareText(context, viewModel.getAsPlainText()) },
                SheetAction(Icons.Rounded.ContentCopy, tr("copy_text"), "copy_text") { copy(viewModel.getAsPlainText()) },
                SheetAction(Icons.Rounded.UploadFile, tr("share_markdown")) {
                    val name = note.title.replace(Regex("[\\\\/:*?\"<>|\n]"), " ").trim().take(60).ifEmpty { "poem" }
                    val file = File(shareDir(context), "$name.md")
                    file.writeText(viewModel.getAsMarkdownString())
                    shareFile(context, file, "text/markdown")
                },
                SheetAction(Icons.Rounded.Code, tr("copy_markdown")) { copy(viewModel.getAsMarkdownString()) }
            )
        )

        EditorSheet.SHARE_IMAGE -> ShareImageSheet(note.title, blockContext, dismiss)

        EditorSheet.READER -> AppSheet(onDismiss = dismiss, title = tr("reading")) { ReaderSettings(viewModel) }

        EditorSheet.MORE -> ActionSheet(
            title = note.title.ifBlank { tr("untitled") }, onDismiss = dismiss,
            actions = listOfNotNull(
                SheetAction(Icons.Rounded.Tag, tr("tags"), "action_tags") { onSheet(EditorSheet.TAGS) },
                SheetAction(Icons.Rounded.PushPin, tr(if (note.isPinned) "unpin" else "pin"), "action_pin") { viewModel.togglePinned(note) },
                SheetAction(Icons.Rounded.Code, tr(if (viewModel.isRawMarkdownPreview) "editor_wysiwyg_mode" else "editor_markdown_mode"), "action_markdown") {
                    viewModel.isRawMarkdownPreview = !viewModel.isRawMarkdownPreview
                },
                if (editor.hasMarkdownSymbols) {
                    SheetAction(Icons.Rounded.AutoFixHigh, tr("convert_markdown"), "action_convert") {
                        editor.convertMarkdownSymbols()
                        viewModel.showMessage(tr("converted_markdown"), tr("undo")) { editor.undo() }
                    }
                } else null,
                SheetAction(Icons.Rounded.Delete, tr("move_to_trash"), "action_delete", destructive = true) { viewModel.trashNote(note.id) }
            )
        )

        EditorSheet.TAGS -> TagSheet(viewModel, note, dismiss)

        EditorSheet.LINK -> {
            val uid = editor.focusedUid
            val selection = editor.selection
            val current = editor.activeStyles.firstOrNull { it.startsWith(InlineStyle.LINK) }?.removePrefix(InlineStyle.LINK).orEmpty()
            TextInputDialog(
                title = tr("link"), label = tr("link_address"), confirm = tr("save"), isFarsi = isFarsi, tag = "link", initial = current,
                allowEmpty = current.isNotEmpty(), // emptying the field removes the link
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                onConfirm = { editor.setLink(it) },
                onDismiss = {
                    dismiss()
                    if (uid != null) editor.requestFocus(uid, selection)
                }
            )
        }
    }
}

@Composable
private fun TagSheet(viewModel: PoetryViewModel, note: NoteEntity, onDismiss: () -> Unit) {
    val isFarsi = viewModel.isFarsi
    fun tr(key: String) = Translations.get(key, isFarsi)
    val tags = Tags.parse(note.tags)
    val allTags by viewModel.allTagsFlow.collectAsState()
    var typed by remember { mutableStateOf("") }
    val add = { tag: String ->
        if (Tags.clean(tag).isNotEmpty()) viewModel.updateNoteTags(tags + tag)
        typed = ""
    }
    AppSheet(
        // A tag that was typed but not confirmed still counts
        onDismiss = {
            if (typed.isNotBlank()) add(typed)
            onDismiss()
        },
        title = tr("tags")
    ) {
        OutlinedTextField(
            value = typed,
            onValueChange = { value -> if (value.any { it in ",،؛;" }) add(value) else typed = value },
            label = { Text(tr("add_tag")) },
            singleLine = true,
            shape = MaterialTheme.shapes.large,
            textStyle = MaterialTheme.typography.bodyLarge.forUserText(),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add(typed) }),
            trailingIcon = {
                IconButton(onClick = { add(typed) }, enabled = typed.isNotBlank(), modifier = Modifier.testTag("tag_add_btn")) {
                    Icon(Icons.Rounded.Add, contentDescription = tr("add_tag"))
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tag_input")
        )
        FlowRow(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            tags.forEach { tag ->
                InputChip(
                    selected = true,
                    onClick = { viewModel.updateNoteTags(tags - tag) },
                    label = { Text("#$tag") },
                    trailingIcon = { Icon(Icons.Rounded.Close, contentDescription = tr("delete"), modifier = Modifier.size(18.dp)) },
                    modifier = Modifier.testTag("tag_chip_$tag")
                )
            }
        }
        val query = TextNormalizer.fold(Tags.clean(typed))
        val suggestions = allTags.filter { tag -> tags.none { Tags.same(it, tag) } && TextNormalizer.fold(tag).contains(query) }.take(30)
        if (suggestions.isNotEmpty()) {
            SectionLabel(tr("tag_suggestions"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                suggestions.forEach { tag ->
                    FilterChip(selected = false, onClick = { add(tag) }, label = { Text("#$tag") }, modifier = Modifier.testTag("tag_suggestion_$tag"))
                }
            }
        }
    }
}

/** A picture on its own, with pinch to zoom. */
@Composable
private fun ImageViewer(block: EditorBlock, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transform = rememberTransformableState { zoom, pan, _ ->
        scale = (scale * zoom).coerceIn(1f, 6f)
        offset = if (scale == 1f) Offset.Zero else offset + pan * scale
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .transformable(transform)
                .clickable(interactionSource = null, indication = null) { onDismiss() }
        ) {
            AsyncImage(
                model = MediaFiles.resolve(context, block.text),
                contentDescription = block.meta,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            )
            IconButton(onClick = onDismiss, modifier = Modifier.statusBarsPadding().padding(8.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White)
            }
        }
    }
}
