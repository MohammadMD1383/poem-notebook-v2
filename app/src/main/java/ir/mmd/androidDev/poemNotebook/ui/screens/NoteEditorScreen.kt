package ir.mmd.androidDev.poemNotebook.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity
import ir.mmd.androidDev.poemNotebook.ui.translation.Translations
import ir.mmd.androidDev.poemNotebook.ui.viewmodel.PoetryViewModel
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun NoteEditorScreen(
    viewModel: PoetryViewModel,
    modifier: Modifier = Modifier
) {
    val note = viewModel.activeNote
    val isFarsi = viewModel.isFarsi
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    if (note == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    var isEditable by remember { mutableStateOf(false) }
    var showBlockSelectorMenu by remember { mutableStateOf(false) }
    var focusedBlockIndex by remember { mutableStateOf<Int?>(null) }
    var showMarkdownExportDialog by remember { mutableStateOf(false) }
    var showInlineShareMenu by remember { mutableStateOf(false) }

    // Tag editing support
    var tagsInput by remember(note.tags) { mutableStateOf(note.tags) }
    var typedTagText by remember { mutableStateOf("") }

    Scaffold(
        modifier = modifier.testTag("editor_screen"),
        topBar = {
            Box(modifier = Modifier.fillMaxWidth()) {
                TopAppBar(
                    title = {
                        if (isEditable) {
                            BasicTextField(
                                value = note.title,
                                onValueChange = { viewModel.renameNoteActive(it) },
                                textStyle = TextStyle(
                                    fontFamily = FontFamily.Default,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left,
                                    letterSpacing = 0.sp
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 12.dp)
                                    .testTag("editor_note_title")
                            )
                        } else {
                            Text(
                                text = note.title,
                                style = TextStyle(
                                    fontFamily = FontFamily.Default,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left,
                                    letterSpacing = 0.sp
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(end = 12.dp)
                                    .testTag("editor_note_title")
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { viewModel.navigateToScreen("explorer") }) {
                            Icon(
                                imageVector = if (isFarsi) Icons.AutoMirrored.Rounded.ArrowForward else Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    },
                    actions = {
                        // Edit/Read-only Toggle
                        IconButton(
                            onClick = {
                                isEditable = !isEditable
                                if (!isEditable) {
                                    focusedBlockIndex = null
                                    focusManager.clearFocus()
                                }
                            },
                            modifier = Modifier.testTag("edit_toggle_btn")
                        ) {
                            Icon(
                                imageVector = if (isEditable) Icons.Rounded.Check else Icons.Rounded.Edit,
                                contentDescription = if (isEditable) "Done" else "Edit Note",
                                tint = if (isEditable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // WYSIWYG vs Raw Markdown Preview toggle
                        IconButton(
                            onClick = { viewModel.isRawMarkdownPreview = !viewModel.isRawMarkdownPreview }
                        ) {
                            Icon(
                                imageVector = if (viewModel.isRawMarkdownPreview) Icons.Rounded.Visibility else Icons.Rounded.Code,
                                contentDescription = "Toggle Mode",
                                tint = if (viewModel.isRawMarkdownPreview) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        // Share / Export menu
                        IconButton(onClick = { showInlineShareMenu = true }) {
                            Icon(imageVector = Icons.Rounded.Share, contentDescription = "Export")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.primary
                    )
                )

                // Inline share menu over TopAppBar
                AnimatedVisibility(
                    visible = showInlineShareMenu,
                    enter = slideInHorizontally(initialOffsetX = { if (isFarsi) -it else it }) + fadeIn(),
                    exit = slideOutHorizontally(targetOffsetX = { if (isFarsi) -it else it }) + fadeOut(),
                    modifier = Modifier
                        .matchParentSize()
                        .zIndex(3f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Dismiss icon
                        IconButton(
                            onClick = { showInlineShareMenu = false },
                            modifier = Modifier.testTag("close_inline_share_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close share menu",
                                tint = MaterialTheme.colorScheme.onBackground,
                                modifier = Modifier.size(24.dp)
                            )
                        }

                        // Horizontally scrollable row of pills
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Pill 1: Copy Markdown
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .clickable {
                                        val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        clip.setPrimaryClip(android.content.ClipData.newPlainText("Markdown Note", viewModel.getAsMarkdownString()))
                                        Toast.makeText(context, Translations.get("copied_to_clipboard", isFarsi), Toast.LENGTH_SHORT).show()
                                        showInlineShareMenu = false
                                    }
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .testTag("share_pill_copy_md"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isFarsi) "کپی Markdown" else "Copy MD",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }

                            // Pill 2: Copy Plain Text
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .clickable {
                                        val listText = viewModel.editorBlocks.joinToString("\n\n") { it.content }
                                        val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                        clip.setPrimaryClip(android.content.ClipData.newPlainText("Plain Text Note", listText))
                                        Toast.makeText(context, Translations.get("copied_to_clipboard", isFarsi), Toast.LENGTH_SHORT).show()
                                        showInlineShareMenu = false
                                    }
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .testTag("share_pill_copy_text"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isFarsi) "کپی متن" else "Copy Text",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }

                            // Pill 3: Share Markdown
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .clickable {
                                        val textToShare = viewModel.getAsMarkdownString()
                                        val sendIntent = Intent().apply {
                                            action = Intent.ACTION_SEND
                                            putExtra(Intent.EXTRA_TEXT, textToShare)
                                            type = "text/plain"
                                        }
                                        val shareIntent = Intent.createChooser(sendIntent, "Share Markdown Note")
                                        context.startActivity(shareIntent)
                                        showInlineShareMenu = false
                                    }
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .testTag("share_pill_share_md"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isFarsi) "اشتراک MD" else "Share MD",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }

                            // Pill 4: Share Plain Text
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .clickable {
                                        val textToShare = viewModel.editorBlocks.joinToString("\n\n") { it.content }
                                        val sendIntent = Intent().apply {
                                            action = Intent.ACTION_SEND
                                            putExtra(Intent.EXTRA_TEXT, textToShare)
                                            type = "text/plain"
                                        }
                                        val shareIntent = Intent.createChooser(sendIntent, "Share Plain Text")
                                        context.startActivity(shareIntent)
                                        showInlineShareMenu = false
                                    }
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .testTag("share_pill_share_text"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (isFarsi) "اشتراک متنی" else "Share Text",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .background(MaterialTheme.colorScheme.background)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    focusedBlockIndex = null
                    focusManager.clearFocus()
                }
        ) {

            if (viewModel.isRawMarkdownPreview) {
                // Raw Markdown View Mode
                val markdownCode = viewModel.getAsMarkdownString()
                val clipboard = LocalClipboard.current
                val coroutineScope = rememberCoroutineScope()
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = Translations.get("editor_markdown_mode", isFarsi),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        IconButton(onClick = {
                            coroutineScope.launch {
                                clipboard.setClipEntry(ClipEntry(android.content.ClipData.newPlainText("Markdown Content", markdownCode)))
                            }
                            Toast.makeText(context, Translations.get("copied_to_clipboard", isFarsi), Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy Markdown Content")
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedCard(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f),
                        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f))
                    ) {
                        Box(modifier = Modifier.fillMaxSize().padding(16.dp)) {
                            LazyColumn(modifier = Modifier.fillMaxSize()) {
                                item {
                                    Text(
                                        text = markdownCode,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // WYSIWYG Block-based Editor Mode
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            focusedBlockIndex = null
                            focusManager.clearFocus()
                        }
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(bottom = 120.dp, top = 8.dp)
                    ) {
                        item {
                            if (isEditable) {
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    colors = CardDefaults.cardColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.15f)
                                    ),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp)
                                    ) {
                                        // Header info
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.LocalOffer,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text(
                                                    text = Translations.get("tags", isFarsi),
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(8.dp))

                                        val tagsList = remember(tagsInput) {
                                            tagsInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                        }

                                        FlowRow(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            tagsList.forEach { tag ->
                                                Card(
                                                    colors = CardDefaults.cardColors(
                                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                                    ),
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                                    modifier = Modifier.testTag("tag_chip_${tag}")
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        modifier = Modifier.padding(start = 10.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Text(
                                                            text = "#$tag",
                                                            style = MaterialTheme.typography.bodySmall.copy(
                                                                fontWeight = FontWeight.Bold,
                                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                                            )
                                                        )
                                                        IconButton(
                                                            onClick = {
                                                                val newList = tagsList.toMutableList()
                                                                newList.remove(tag)
                                                                val updated = newList.joinToString(",")
                                                                tagsInput = updated
                                                                viewModel.updateNoteTags(updated)
                                                            },
                                                            modifier = Modifier.size(24.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Close,
                                                                contentDescription = "Remove tag",
                                                                tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f),
                                                                modifier = Modifier.size(12.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            // Compact inline BasicTextField for new tags - no add button!
                                            Box(
                                                modifier = Modifier
                                                    .widthIn(min = 120.dp)
                                                    .padding(vertical = 4.dp)
                                            ) {
                                                BasicTextField(
                                                    value = typedTagText,
                                                    onValueChange = { newVal ->
                                                        // Split by space, comma or Persian comma to trigger add
                                                        if (newVal.endsWith(" ") || newVal.endsWith(",") || newVal.endsWith("،")) {
                                                            val cleanTag = newVal.trim().removeSuffix(",").removeSuffix("،").trim()
                                                            if (cleanTag.isNotEmpty() && !tagsList.contains(cleanTag)) {
                                                                val newList = tagsList.toMutableList()
                                                                newList.add(cleanTag)
                                                                val updated = newList.joinToString(",")
                                                                tagsInput = updated
                                                                viewModel.updateNoteTags(updated)
                                                            }
                                                            typedTagText = ""
                                                        } else {
                                                            typedTagText = newVal
                                                        }
                                                    },
                                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        fontSize = 13.sp
                                                    ),
                                                    singleLine = true,
                                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("note_tags_outlined_input"),
                                                    decorationBox = { innerTextField ->
                                                        if (typedTagText.isEmpty()) {
                                                            Text(
                                                                text = if (isFarsi) "+ افزودن برچسب (با فاصله)..." else "+ add tag (use space)...",
                                                                fontSize = 12.sp,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                                            )
                                                        }
                                                        innerTextField()
                                                    }
                                                )
                                            }
                                        }

                                        // Auto-complete suggestions scrollbar
                                        val allUniqueTags by viewModel.allTagsFlow.collectAsState()
                                        val suggestedTags = remember(allUniqueTags, tagsList, typedTagText) {
                                            allUniqueTags.filter { tag ->
                                                tag !in tagsList && (typedTagText.isEmpty() || tag.contains(typedTagText, ignoreCase = true))
                                            }
                                        }

                                        if (suggestedTags.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Text(
                                                text = if (isFarsi) "پیشنهادها:" else "Suggestions:",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                                modifier = Modifier.padding(start = 4.dp, bottom = 4.dp)
                                            )
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                suggestedTags.forEach { tag ->
                                                    Card(
                                                        colors = CardDefaults.cardColors(
                                                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                                        ),
                                                        shape = RoundedCornerShape(8.dp),
                                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)),
                                                        modifier = Modifier
                                                            .clickable {
                                                                val newList = tagsList.toMutableList()
                                                                newList.add(tag)
                                                                val updated = newList.joinToString(",")
                                                                tagsInput = updated
                                                                viewModel.updateNoteTags(updated)
                                                                typedTagText = ""
                                                            }
                                                            .testTag("tag_suggestion_${tag}")
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                        ) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Add,
                                                                contentDescription = "Add suggestion",
                                                                tint = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(12.dp)
                                                            )
                                                            Text(
                                                                text = tag,
                                                                style = MaterialTheme.typography.bodySmall.copy(
                                                                    fontWeight = FontWeight.Medium,
                                                                    color = MaterialTheme.colorScheme.primary
                                                                )
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            } else {
                                // Read-only elegant tag chips row
                                val tagsList = remember(tagsInput) {
                                    tagsInput.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                                }
                                if (tagsList.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.LocalOffer,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Row(
                                            modifier = Modifier
                                                .weight(1f)
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            tagsList.forEach { tag ->
                                                Card(
                                                    colors = CardDefaults.cardColors(
                                                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                                                    ),
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
                                                ) {
                                                    Text(
                                                        text = "#$tag",
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontWeight = FontWeight.Bold,
                                                            color = MaterialTheme.colorScheme.primary
                                                        ),
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 4.dp),
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)
                            )
                        }

                        itemsIndexed(viewModel.editorBlocks) { index, block ->
                            val isFocused = (index == focusedBlockIndex)

                            BlockCard(
                                block = block,
                                isFarsi = isFarsi,
                                isFocused = isFocused,
                                isEditable = isEditable,
                                onContentChange = { updatedContent ->
                                    viewModel.updateBlock(index, block.copy(content = updatedContent))
                                },
                                onMetaChange = { updatedMeta ->
                                    viewModel.updateBlock(index, block.copy(meta = updatedMeta))
                                },
                                onFocus = {
                                    focusedBlockIndex = index
                                }
                            )
                        }

                        // Bottom Spacer / Quick Tap Block Addition area
                        if (isEditable) {
                            item {
                                Spacer(modifier = Modifier.height(32.dp))
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { showBlockSelectorMenu = true }
                                        .testTag("add_block_btn"),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(16.dp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(imageVector = Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = Translations.get("add_block", isFarsi),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Sticky bottom block controls toolbar
                    if (isEditable && focusedBlockIndex != null) {
                        val activeBlock = viewModel.editorBlocks.getOrNull(focusedBlockIndex!!)
                        if (activeBlock != null) {
                            val activeBlockIndex = focusedBlockIndex!!
                            Card(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .padding(16.dp)
                                    .navigationBarsPadding(),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            // Block type morph dropdown selector
                                            var showMorphMenu by remember { mutableStateOf(false) }
                                            Box {
                                                TextButton(onClick = { showMorphMenu = true }) {
                                                    Text(activeBlock.type, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp))
                                                }
                                                DropdownMenu(expanded = showMorphMenu, onDismissRequest = { showMorphMenu = false }) {
                                                    listOf("PARAGRAPH", "H1", "H2", "H3", "BULLET_LIST", "NUMBER_LIST", "BLOCKQUOTE", "DIVIDER", "TABLE").forEach { t ->
                                                        DropdownMenuItem(
                                                            text = { Text(t) },
                                                            onClick = {
                                                                viewModel.updateBlock(activeBlockIndex, activeBlock.copy(type = t))
                                                                showMorphMenu = false
                                                            }
                                                        )
                                                    }
                                                }
                                            }

                                            // RTL direction override
                                            IconButton(
                                                onClick = { 
                                                    viewModel.updateBlock(activeBlockIndex, activeBlock.copy(isRtl = true))
                                                },
                                                colors = IconButtonDefaults.iconButtonColors(
                                                    containerColor = if (activeBlock.isRtl == true) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                                    contentColor = if (activeBlock.isRtl == true) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                                ),
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.AlignHorizontalRight, contentDescription = null, modifier = Modifier.size(18.dp))
                                            }
                                                IconButton(onClick = { 
                                                    viewModel.updateBlock(activeBlockIndex, activeBlock.copy(isRtl = false))
                                                },
                                                colors = IconButtonDefaults.iconButtonColors(
                                                    containerColor = if (activeBlock.isRtl == false) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                                    contentColor = if (activeBlock.isRtl == false) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                                ),
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.AlignHorizontalLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                                                }
                                                IconButton(onClick = { 
                                                    viewModel.updateBlock(activeBlockIndex, activeBlock.copy(isRtl = null))
                                                },
                                                colors = IconButtonDefaults.iconButtonColors(
                                                    containerColor = if (activeBlock.isRtl == null) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                                    contentColor = if (activeBlock.isRtl == null) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                                ),
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(Icons.Rounded.Autorenew, contentDescription = null, modifier = Modifier.size(18.dp))
                                                }

                                            VerticalDivider(modifier = Modifier.height(20.dp).padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.outline)

                                            // Alignment overrides: Left, Center, Right aligned
                                            IconButton(
                                                onClick = {
                                                    val nextAlign = if (activeBlock.alignment == "LEFT") null else "LEFT"
                                                    viewModel.updateBlock(activeBlockIndex, activeBlock.copy(alignment = nextAlign))
                                                },
                                                modifier = Modifier.size(32.dp),
                                                colors = IconButtonDefaults.iconButtonColors(
                                                    containerColor = if (activeBlock.alignment == "LEFT") MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                                    contentColor = if (activeBlock.alignment == "LEFT") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.FormatAlignLeft, contentDescription = "Left Align", modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(
                                                onClick = {
                                                    val nextAlign = if (activeBlock.alignment == "CENTER") null else "CENTER"
                                                    viewModel.updateBlock(activeBlockIndex, activeBlock.copy(alignment = nextAlign))
                                                },
                                                modifier = Modifier.size(32.dp),
                                                colors = IconButtonDefaults.iconButtonColors(
                                                    containerColor = if (activeBlock.alignment == "CENTER") MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                                    contentColor = if (activeBlock.alignment == "CENTER") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            ) {
                                                Icon(Icons.Rounded.FormatAlignCenter, contentDescription = "Center Align", modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(
                                                onClick = {
                                                    val nextAlign = if (activeBlock.alignment == "RIGHT") null else "RIGHT"
                                                    viewModel.updateBlock(activeBlockIndex, activeBlock.copy(alignment = nextAlign))
                                                },
                                                modifier = Modifier.size(32.dp),
                                                colors = IconButtonDefaults.iconButtonColors(
                                                    containerColor = if (activeBlock.alignment == "RIGHT") MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                                    contentColor = if (activeBlock.alignment == "RIGHT") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            ) {
                                                Icon(Icons.AutoMirrored.Rounded.FormatAlignRight, contentDescription = "Right Align", modifier = Modifier.size(18.dp))
                                            }

                                            VerticalDivider(modifier = Modifier.height(20.dp).padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.outline)

                                                IconButton(
                                                    onClick = { 
                                                        if (activeBlockIndex > 0) {
                                                            viewModel.moveBlockUp(activeBlockIndex)
                                                            focusedBlockIndex = activeBlockIndex - 1
                                                        }
                                                    },
                                                    enabled = activeBlockIndex > 0
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.ArrowUpward, 
                                                        contentDescription = null, 
                                                        modifier = Modifier.size(18.dp),
                                                        tint = if (activeBlockIndex > 0) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { 
                                                        if (activeBlockIndex < viewModel.editorBlocks.lastIndex) {
                                                            viewModel.moveBlockDown(activeBlockIndex)
                                                            focusedBlockIndex = activeBlockIndex + 1
                                                        }
                                                    },
                                                    enabled = activeBlockIndex < viewModel.editorBlocks.lastIndex
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.ArrowDownward, 
                                                        contentDescription = null, 
                                                        modifier = Modifier.size(18.dp),
                                                        tint = if (activeBlockIndex < viewModel.editorBlocks.lastIndex) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                                    )
                                                }
                                                IconButton(onClick = { 
                                                    viewModel.deleteBlock(activeBlockIndex)
                                                    focusedBlockIndex = null
                                                    focusManager.clearFocus()
                                                }) {
                                                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                                                }
                                        }

                                        if (activeBlock.type == "TABLE") {
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))
                                            
                                            val tblData = remember(activeBlock.content) {
                                                try {
                                                    if (activeBlock.content.isBlank()) {
                                                        JSONObject("""{"cells":[["",""],["",""]]}""")
                                                    } else {
                                                        JSONObject(activeBlock.content)
                                                    }
                                                } catch (_: Exception) {
                                                    JSONObject("""{"cells":[["",""],["",""]]}""")
                                                }
                                            }
                                            val rows = remember(tblData) {
                                                val list = mutableListOf<MutableList<String>>()
                                                try {
                                                    val cells = tblData.getJSONArray("cells")
                                                    for (r in 0 until cells.length()) {
                                                        val rowCells = cells.getJSONArray(r)
                                                        val rowList = mutableListOf<String>()
                                                        for (c in 0 until rowCells.length()) {
                                                            rowList.add(rowCells.optString(c, ""))
                                                        }
                                                        list.add(rowList)
                                                    }
                                                } catch (_: Exception) {
                                                    list.add(mutableListOf("", ""))
                                                    list.add(mutableListOf("", ""))
                                                }
                                                list
                                            }
                                            val rowCount = rows.size
                                            val colCount = if (rowCount > 0) rows[0].size else 0

                                            // We use a local helper to serialize and update
                                            fun updateTableContent(updatedRows: List<List<String>>) {
                                                val newTbl = JSONObject()
                                                val cellsArray = JSONArray()
                                                for (r in updatedRows) {
                                                    val rowArray = JSONArray()
                                                    for (c in r) {
                                                        rowArray.put(c)
                                                    }
                                                    cellsArray.put(rowArray)
                                                }
                                                newTbl.put("cells", cellsArray)
                                                viewModel.updateBlock(activeBlockIndex, activeBlock.copy(content = newTbl.toString()))
                                            }

                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                // Add Row Button
                                                TextButton(
                                                    onClick = {
                                                        val newRow = mutableListOf<String>()
                                                        repeat(colCount) { newRow.add("") }
                                                        rows.add(newRow)
                                                        updateTableContent(rows)
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(Translations.get("table_add_row", isFarsi), fontSize = 11.sp)
                                                }

                                                // Add Column Button
                                                TextButton(
                                                    onClick = {
                                                        for (row in rows) {
                                                            row.add("")
                                                        }
                                                        updateTableContent(rows)
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(Translations.get("table_add_col", isFarsi), fontSize = 11.sp)
                                                }

                                                // Delete last Row Button
                                                TextButton(
                                                    onClick = {
                                                        if (rows.size > 1) {
                                                            rows.removeAt(rows.lastIndex)
                                                            updateTableContent(rows)
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                                ) {
                                                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(Translations.get("table_del_row", isFarsi), fontSize = 11.sp)
                                                }

                                                // Delete last Column Button
                                                TextButton(
                                                    onClick = {
                                                        if (colCount > 1) {
                                                            for (row in rows) {
                                                                row.removeAt(row.lastIndex)
                                                            }
                                                            updateTableContent(rows)
                                                        }
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp),
                                                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                                ) {
                                                    Icon(Icons.Rounded.Delete, contentDescription = null, modifier = Modifier.size(14.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(Translations.get("table_del_col", isFarsi), fontSize = 11.sp)
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

    // --- Block Type Selection Overlay Dialog ---
    if (showBlockSelectorMenu) {
        val blockTypes = listOf(
            Triple("PARAGRAPH", Translations.get("paragraph", isFarsi), Icons.AutoMirrored.Rounded.Notes),
            Triple("H1", Translations.get("h1", isFarsi), Icons.Rounded.TextIncrease),
            Triple("H2", Translations.get("h2", isFarsi), Icons.Rounded.Title),
            Triple("H3", Translations.get("h3", isFarsi), Icons.Rounded.Subtitles),
            Triple("BULLET_LIST", Translations.get("bullet_list", isFarsi), Icons.Rounded.FormatListNumbered),
            Triple("NUMBER_LIST", Translations.get("numbered_list", isFarsi), Icons.AutoMirrored.Rounded.FormatListBulleted),
            Triple("BLOCKQUOTE", Translations.get("blockquote", isFarsi), Icons.Rounded.FormatQuote),
            Triple("CODE", Translations.get("code_block", isFarsi), Icons.Rounded.Terminal),
            Triple("TABLE", Translations.get("table", isFarsi), Icons.Rounded.TableChart),
            Triple("IMAGE", Translations.get("image", isFarsi), Icons.Rounded.Image),
            Triple("DIVIDER", Translations.get("divider", isFarsi), Icons.Rounded.LineStyle)
        )

        AlertDialog(
            onDismissRequest = { showBlockSelectorMenu = false },
            title = { Text(Translations.get("add_block", isFarsi)) },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(blockTypes.size) { i ->
                        val item = blockTypes[i]
                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            onClick = {
                                viewModel.addNewBlockAtEnd(item.first)
                                showBlockSelectorMenu = false
                            }
                        ) {
                            Icon(item.third, contentDescription = null)
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(item.second)
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showBlockSelectorMenu = false }) {
                    Text(Translations.get("cancel", isFarsi))
                }
            }
        )
    }

    // --- Share / Export Document Options dialog ---
    if (showMarkdownExportDialog) {
        AlertDialog(
            onDismissRequest = { showMarkdownExportDialog = false },
            title = { Text(Translations.get("export", isFarsi)) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Export markdown file
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            clip.setPrimaryClip(android.content.ClipData.newPlainText("Markdown Poem", viewModel.getAsMarkdownString()))
                            Toast.makeText(context, Translations.get("copied_to_clipboard", isFarsi), Toast.LENGTH_SHORT).show()
                            showMarkdownExportDialog = false
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.InsertDriveFile, contentDescription = null)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(Translations.get("export_markdown", isFarsi))
                    }

                    // Export text file
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val listText = viewModel.editorBlocks.joinToString("\n\n") { it.content }
                            val clip = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                            clip.setPrimaryClip(android.content.ClipData.newPlainText("Plain Text Poem", listText))
                            Toast.makeText(context, Translations.get("copied_to_clipboard", isFarsi), Toast.LENGTH_SHORT).show()
                            showMarkdownExportDialog = false
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.TextSnippet, contentDescription = null)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(Translations.get("export_plain", isFarsi))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showMarkdownExportDialog = false }) {
                    Text(Translations.get("cancel", isFarsi))
                }
            }
        )
    }
}

@Composable
fun BlockCard(
    block: BlockEntity,
    isFarsi: Boolean,
    isFocused: Boolean,
    isEditable: Boolean,
    onContentChange: (String) -> Unit,
    onMetaChange: (String) -> Unit,
    onFocus: () -> Unit
) {
    // Determine layout directions
    val blockIsRtl = when (block.isRtl) {
        true -> true
        false -> false
        null -> {
            // Auto detection algorithm (check if first strong char is Persian/Arabic)
            val firstChar = block.content.trim().firstOrNull() ?: ' '
            firstChar.code in 0x0600..0x06FF || firstChar.code in 0x0750..0x077F || firstChar.code in 0xFB50..0xFDFF || firstChar.code in 0xFE70..0xFEFF
        }
    }
    val defaultAlignment = if (blockIsRtl) TextAlign.Right else TextAlign.Left
    val blockAlignment = when (block.alignment) {
        "LEFT" -> TextAlign.Left
        "CENTER" -> TextAlign.Center
        "RIGHT" -> TextAlign.Right
        else -> defaultAlignment
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isEditable) { onFocus() }
            .border(
                width = if (isFocused && isEditable) 1.5.dp else 0.dp,
                color = if (isFocused && isEditable) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            ),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        val blockLayoutDirection = if (blockIsRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        CompositionLocalProvider(LocalLayoutDirection provides blockLayoutDirection) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
            // RENDER INDIVIDUAL BLOCK TYPE
            when (block.type) {
                "H1" -> {
                    BasicTextField(
                        value = block.content,
                        onValueChange = onContentChange,
                        readOnly = !isEditable,
                        modifier = Modifier.fillMaxWidth().testTag("block_input_h1").onFocusChanged { if (isEditable && it.isFocused) onFocus() },
                        textStyle = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = blockAlignment,
                            letterSpacing = 0.sp
                        )
                    )
                }
                "H2" -> {
                    BasicTextField(
                        value = block.content,
                        onValueChange = onContentChange,
                        readOnly = !isEditable,
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (isEditable && it.isFocused) onFocus() },
                        textStyle = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = blockAlignment,
                            letterSpacing = 0.sp
                        )
                    )
                }
                "H3" -> {
                    BasicTextField(
                        value = block.content,
                        onValueChange = onContentChange,
                        readOnly = !isEditable,
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (isEditable && it.isFocused) onFocus() },
                        textStyle = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = blockAlignment,
                            letterSpacing = 0.sp
                        )
                    )
                }
                "BULLET_LIST" -> {
                    val primaryColor = MaterialTheme.colorScheme.primary
                    BasicTextField(
                        value = block.content,
                        onValueChange = onContentChange,
                        readOnly = !isEditable,
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (isEditable && it.isFocused) onFocus() },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = blockAlignment,
                            letterSpacing = 0.sp
                        ),
                        visualTransformation = BulletListVisualTransformation(bulletColor = primaryColor, isRtl = blockIsRtl)
                    )
                }
                "NUMBER_LIST" -> {
                    val primaryColor = MaterialTheme.colorScheme.primary
                    BasicTextField(
                        value = block.content,
                        onValueChange = onContentChange,
                        readOnly = !isEditable,
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (isEditable && it.isFocused) onFocus() },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = blockAlignment,
                            letterSpacing = 0.sp
                        ),
                        visualTransformation = NumberListVisualTransformation(startNumStr = block.meta ?: "1", numberColor = primaryColor, isRtl = blockIsRtl)
                    )
                }
                "BLOCKQUOTE" -> {
                    // Styled as an elegant Persian verse block with gold left/right border
                    val tertiaryColor = MaterialTheme.colorScheme.tertiary
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.05f), shape = RoundedCornerShape(6.dp))
                            .drawBehind {
                                val barWidth = 3.dp.toPx()
                                if (blockIsRtl) {
                                    // Draw on the far right edge of the container
                                    drawRect(
                                        color = tertiaryColor,
                                        topLeft = Offset(size.width - barWidth, 0f),
                                        size = Size(barWidth, size.height)
                                    )
                                } else {
                                    // Draw on the far left edge of the container
                                    drawRect(
                                        color = tertiaryColor,
                                        topLeft = Offset(0f, 0f),
                                        size = Size(barWidth, size.height)
                                    )
                                }
                            }
                            .padding(
                                start = if (blockIsRtl) 16.dp else 20.dp,
                                end = if (blockIsRtl) 20.dp else 16.dp,
                                top = 12.dp,
                                bottom = 12.dp
                            )
                    ) {
                        BasicTextField(
                            value = block.content,
                            onValueChange = onContentChange,
                            readOnly = !isEditable,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { if (isEditable && it.isFocused) onFocus() },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = blockAlignment,
                                letterSpacing = 0.5.sp
                            )
                        )
                    }
                }
                "CODE" -> {
                    // Code Block view
                    val codeLanguage = block.meta ?: "kotlin"
                    var showLangMenu by remember { mutableStateOf(false) }

                    Card(
                        modifier = Modifier.fillMaxWidth().border(0.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp)),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = { showLangMenu = true },
                                    enabled = isEditable,
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Text(codeLanguage, color = if (isEditable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                                }

                                if (showLangMenu) {
                                    val langs = listOf("kotlin", "java", "python", "html", "css", "javascript", "bash", "sql")
                                    DropdownMenu(expanded = showLangMenu, onDismissRequest = { showLangMenu = false }) {
                                        langs.forEach { l ->
                                            DropdownMenuItem(
                                                text = { Text(l) },
                                                onClick = {
                                                    onMetaChange(l)
                                                    showLangMenu = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            BasicTextField(
                                value = block.content,
                                onValueChange = onContentChange,
                                readOnly = !isEditable,
                                modifier = Modifier.fillMaxWidth().onFocusChanged { if (isEditable && it.isFocused) onFocus() },
                                textStyle = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 14.sp,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Left
                                )
                            )
                        }
                    }
                }
                "TABLE" -> {
                    // Simple table parser & editor
                    val tblData = remember(block.content) {
                        try {
                            if (block.content.isBlank()) {
                                JSONObject("""{"cells":[["",""],["",""]]}""")
                            } else {
                                JSONObject(block.content)
                            }
                        } catch (_: Exception) {
                            JSONObject("""{"cells":[["",""],["",""]]}""")
                        }
                    }

                    TableBlockEditor(
                        tblData = tblData,
                        isFarsi = isFarsi,
                        isEditable = isEditable,
                        onTableDataChange = { updated ->
                            onContentChange(updated.toString())
                        },
                        onFocus = onFocus
                    )
                }
                "DIVIDER" -> {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                }
                "IMAGE" -> {
                    val context = LocalContext.current
                    val launcher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.GetContent()
                    ) { uri: Uri? ->
                        uri?.let {
                            // Copy custom selected original media into local app media files
                            val destFile = File(File(context.filesDir, "media"), "img_${System.currentTimeMillis()}.jpg")
                            if (destFile.parentFile?.exists() != true) destFile.parentFile?.mkdirs()
                            try {
                                context.contentResolver.openInputStream(it)?.use { input ->
                                    FileOutputStream(destFile).use { output ->
                                        input.copyTo(output)
                                    }
                                }
                                onContentChange(destFile.absolutePath)
                            } catch (_: Exception) {
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (block.content.isNotBlank() && File(block.content).exists()) {
                            AsyncImage(
                                model = File(block.content),
                                contentDescription = null,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(200.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = isEditable) { onFocus() }
                            )
                        } else {
                            if (isEditable) {
                                // Empty state placeholder
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(130.dp)
                                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                                        .clickable { 
                                            onFocus()
                                            launcher.launch("image/*") 
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(Translations.get("select_image", isFarsi), fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                        }

                        if (isEditable || (block.meta ?: "").isNotEmpty()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            BasicTextField(
                                value = block.meta ?: "",
                                onValueChange = onMetaChange,
                                readOnly = !isEditable,
                                modifier = Modifier.fillMaxWidth().onFocusChanged { if (isEditable && it.isFocused) onFocus() },
                                textStyle = MaterialTheme.typography.bodySmall.copy(
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = blockAlignment,
                                    letterSpacing = 0.sp
                                ),
                                decorationBox = { innerTextField ->
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = if (blockAlignment == TextAlign.Center) Alignment.Center else if (blockIsRtl) Alignment.CenterEnd else Alignment.CenterStart
                                    ) {
                                        if ((block.meta ?: "").isEmpty() && isEditable) {
                                            Text(
                                                text = Translations.get("image_caption", isFarsi),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                                                textAlign = blockAlignment,
                                                modifier = Modifier.fillMaxWidth()
                                            )
                                        }
                                        innerTextField()
                                    }
                                }
                            )
                        }
                    }
                }
                else -> { // DEFAULT PARAGRAPH
                    BasicTextField(
                        value = block.content,
                        onValueChange = onContentChange,
                        readOnly = !isEditable,
                        modifier = Modifier.fillMaxWidth().testTag("block_input_paragraph").onFocusChanged { if (isEditable && it.isFocused) onFocus() },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = blockAlignment,
                            letterSpacing = 0.sp
                        ),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = if (blockAlignment == TextAlign.Center) Alignment.Center else if (blockIsRtl) Alignment.CenterEnd else Alignment.CenterStart
                            ) {
                                if (block.content.isEmpty() && isEditable) {
                                    Text(
                                        text = "متن بند یا شعر...",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f),
                                        textAlign = blockAlignment,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                }
            }

        }
    }
}
}

@Suppress("unused")
@Composable
fun TableBlockEditor(
    tblData: JSONObject,
    isFarsi: Boolean,
    isEditable: Boolean,
    onTableDataChange: (JSONObject) -> Unit,
    onFocus: () -> Unit = {}
) {
    val rows = remember(tblData) {
        val list = mutableListOf<MutableList<String>>()
        try {
            val cells = tblData.getJSONArray("cells")
            for (r in 0 until cells.length()) {
                val rowCells = cells.getJSONArray(r)
                val rowList = mutableListOf<String>()
                for (c in 0 until rowCells.length()) {
                    rowList.add(rowCells.optString(c, ""))
                }
                list.add(rowList)
            }
        } catch (_: Exception) {
            // fallback structure
            list.add(mutableListOf("", ""))
            list.add(mutableListOf("", ""))
        }
        list
    }

    val rowCount = rows.size
    val colCount = if (rowCount > 0) rows[0].size else 0

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.1f))
            .padding(8.dp)
            .clickable(enabled = isEditable) { onFocus() }
    ) {
        // Render Row/Cell Grid
        for (r in 0 until rowCount) {
            Row(modifier = Modifier.fillMaxWidth()) {
                for (c in 0 until colCount) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .border(0.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
                            .padding(6.dp)
                    ) {
                        BasicTextField(
                            value = rows[r][c],
                            onValueChange = { updatedVal ->
                                rows[r][c] = updatedVal
                                // Serialize back to JSONObject
                                val newTbl = JSONObject()
                                val cellsArray = JSONArray()
                                for (innerR in 0 until rowCount) {
                                    val rowArray = JSONArray()
                                    for (innerC in 0 until colCount) {
                                        rowArray.put(rows[innerR][innerC])
                                    }
                                    cellsArray.put(rowArray)
                                }
                                newTbl.put("cells", cellsArray)
                                onTableDataChange(newTbl)
                            },
                            readOnly = !isEditable,
                            textStyle = TextStyle(fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface),
                            modifier = Modifier.fillMaxWidth().onFocusChanged { if (isEditable && it.isFocused) onFocus() }
                        )
                    }
                }
            }
        }
    }
}

@Suppress("unused")
private fun saveTableChanges(rows: List<List<String>>, onTableDataChange: (JSONObject) -> Unit) {
    val newTbl = JSONObject()
    val cellsArray = JSONArray()
    for (r in rows) {
        val rowArray = JSONArray()
        for (c in r) {
            rowArray.put(c)
        }
        cellsArray.put(rowArray)
    }
    newTbl.put("cells", cellsArray)
    onTableDataChange(newTbl)
}

class BulletListVisualTransformation(private val bulletColor: Color, private val isRtl: Boolean) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val originalText = text.text
        val prefix = if (isRtl) "  •" else "•  "
        val prefixLen = prefix.length
        
        val lines = originalText.split("\n")
        val transformedBuilder = AnnotatedString.Builder()
        
        val originalToTransformed = IntArray(originalText.length + 1)
        
        var currentTransformedOffset = 0
        var currentOriginalOffset = 0
        
        lines.forEachIndexed { index, line ->
            transformedBuilder.withStyle(SpanStyle(color = bulletColor, fontWeight = FontWeight.Bold)) {
                append(prefix)
            }
            currentTransformedOffset += prefixLen
            
            for (char in line) {
                originalToTransformed[currentOriginalOffset] = currentTransformedOffset
                transformedBuilder.append(char)
                currentTransformedOffset++
                currentOriginalOffset++
            }
            
            if (index < lines.size - 1) {
                originalToTransformed[currentOriginalOffset] = currentTransformedOffset
                transformedBuilder.append('\n')
                currentTransformedOffset++
                currentOriginalOffset++
            }
        }
        originalToTransformed[currentOriginalOffset] = currentTransformedOffset
        
        val transformedAnnotatedString = transformedBuilder.toAnnotatedString()
        val transformedString = transformedAnnotatedString.text
        
        val transformedToOriginal = IntArray(transformedString.length + 1)
        var originalPtr = 0
        for (i in 0..transformedString.length) {
            while (originalPtr < originalToTransformed.size - 1 && originalToTransformed[originalPtr + 1] <= i) {
                originalPtr++
            }
            transformedToOriginal[i] = originalPtr
        }
        
        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val clamped = offset.coerceIn(0, originalText.length)
                return originalToTransformed[clamped]
            }
            
            override fun transformedToOriginal(offset: Int): Int {
                val clamped = offset.coerceIn(0, transformedString.length)
                return transformedToOriginal[clamped]
            }
        }
        
        return TransformedText(transformedAnnotatedString, offsetMapping)
    }
}

@Suppress("unused")
class NumberListVisualTransformation(private val startNumStr: String, private val numberColor: Color, private val isRtl: Boolean) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val originalText = text.text
        val startNum = startNumStr.toIntOrNull() ?: 1
        
        val lines = originalText.split("\n")
        val transformedBuilder = AnnotatedString.Builder()
        
        val originalToTransformed = IntArray(originalText.length + 1)
        
        var currentTransformedOffset = 0
        var currentOriginalOffset = 0
        
        lines.forEachIndexed { index, line ->
            val num = startNum + index
            val prefix = "$num.  "
            val prefixLen = prefix.length
            
            transformedBuilder.withStyle(SpanStyle(color = numberColor, fontWeight = FontWeight.Bold)) {
                append(prefix)
            }
            currentTransformedOffset += prefixLen
            
            for (char in line) {
                originalToTransformed[currentOriginalOffset] = currentTransformedOffset
                transformedBuilder.append(char)
                currentTransformedOffset++
                currentOriginalOffset++
            }
            
            if (index < lines.size - 1) {
                originalToTransformed[currentOriginalOffset] = currentTransformedOffset
                transformedBuilder.append('\n')
                currentTransformedOffset++
                currentOriginalOffset++
            }
        }
        originalToTransformed[currentOriginalOffset] = currentTransformedOffset
        
        val transformedAnnotatedString = transformedBuilder.toAnnotatedString()
        val transformedString = transformedAnnotatedString.text
        
        val transformedToOriginal = IntArray(transformedString.length + 1)
        var originalPtr = 0
        for (i in 0..transformedString.length) {
            while (originalPtr < originalToTransformed.size - 1 && originalToTransformed[originalPtr + 1] <= i) {
                originalPtr++
            }
            transformedToOriginal[i] = originalPtr
        }
        
        val offsetMapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                val clamped = offset.coerceIn(0, originalText.length)
                return originalToTransformed[clamped]
            }
            
            override fun transformedToOriginal(offset: Int): Int {
                val clamped = offset.coerceIn(0, transformedString.length)
                return transformedToOriginal[clamped]
            }
        }
        
        return TransformedText(transformedAnnotatedString, offsetMapping)
    }
}
