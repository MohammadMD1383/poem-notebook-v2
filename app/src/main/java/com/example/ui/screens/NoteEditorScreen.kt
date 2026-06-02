package com.example.ui.screens

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.database.BlockEntity
import com.example.ui.translation.Translations
import com.example.ui.viewmodel.PoetryViewModel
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

    var showBlockSelectorMenu by remember { mutableStateOf(false) }
    var focusedBlockIndex by remember { mutableStateOf<Int?>(null) }
    var showMarkdownExportDialog by remember { mutableStateOf(false) }

    // Tag editing support
    var tagsInput by remember(note.tags) { mutableStateOf(note.tags) }

    Scaffold(
        modifier = modifier.testTag("editor_screen"),
        topBar = {
            TopAppBar(
                title = {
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
                },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateToScreen("explorer") }) {
                        Icon(
                            imageVector = if (isFarsi) Icons.Default.ArrowForward else Icons.Default.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    // WYSIWYG vs Raw Markdown Preview toggle
                    IconButton(
                        onClick = { viewModel.isRawMarkdownPreview = !viewModel.isRawMarkdownPreview }
                    ) {
                        Icon(
                            imageVector = if (viewModel.isRawMarkdownPreview) Icons.Default.Visibility else Icons.Default.Code,
                            contentDescription = "Toggle Mode",
                            tint = if (viewModel.isRawMarkdownPreview) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Share / Export menu
                    IconButton(onClick = { showMarkdownExportDialog = true }) {
                        Icon(imageVector = Icons.Default.Share, contentDescription = "Export")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.primary
                )
            )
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
            // Comma-separated notes tag row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.LocalOffer,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                BasicTextField(
                    value = tagsInput,
                    onValueChange = {
                        tagsInput = it
                        viewModel.updateNoteTags(it)
                    },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left,
                        letterSpacing = 0.sp
                    ),
                    decorationBox = { innerTextField ->
                        Box(modifier = Modifier.fillMaxWidth()) {
                            if (tagsInput.isEmpty()) {
                                Text(
                                    text = Translations.get("add_tag", isFarsi),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                                    textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            innerTextField()
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("note_tags_input")
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f))

            if (viewModel.isRawMarkdownPreview) {
                // Raw Markdown View Mode
                val markdownCode = viewModel.getAsMarkdownString()
                val clipboard = LocalClipboardManager.current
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
                            clipboard.setText(AnnotatedString(markdownCode))
                            Toast.makeText(context, Translations.get("copied_to_clipboard", isFarsi), Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Default.ContentCopy, contentDescription = "Copy Markdown Content")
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
                        itemsIndexed(viewModel.editorBlocks) { index, block ->
                            val isFocused = (index == focusedBlockIndex)

                            BlockCard(
                                block = block,
                                isFarsi = isFarsi,
                                isFocused = isFocused,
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
                                    Icon(imageVector = Icons.Default.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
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

                    // Sticky bottom block controls toolbar
                    if (focusedBlockIndex != null) {
                        val activeBlock = viewModel.editorBlocks.getOrNull(focusedBlockIndex!!)
                        if (activeBlock != null) {
                            val activeBlockIndex = focusedBlockIndex!!
                            val isBlockRtl = when (activeBlock.isRtl) {
                                true -> true
                                false -> false
                                null -> {
                                    val firstChar = activeBlock.content.trim().firstOrNull() ?: ' '
                                    firstChar.code in 0x0600..0x06FF || firstChar.code in 0x0750..0x077F || firstChar.code in 0xFB50..0xFDFF || firstChar.code in 0xFE70..0xFEFF
                                }
                            }
                            val toolbarLayoutDirection = if (isBlockRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                            
                            CompositionLocalProvider(LocalLayoutDirection provides toolbarLayoutDirection) {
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
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        // Block type morph dropdown selector
                                        var showMorphMenu by remember { mutableStateOf(false) }
                                        Box {
                                            TextButton(onClick = { showMorphMenu = true }) {
                                                Text(activeBlock.type, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                                Icon(Icons.Default.ArrowDropDown, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                            DropdownMenu(expanded = showMorphMenu, onDismissRequest = { showMorphMenu = false }) {
                                                listOf("PARAGRAPH", "H1", "H2", "H3", "BULLET_LIST", "NUMBER_LIST", "BLOCKQUOTE", "DIVIDER").forEach { t ->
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

                                        // Move Up, Down, Delete, and Direction actions
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            // RTL direction override
                                            IconButton(onClick = { 
                                                viewModel.updateBlock(activeBlockIndex, activeBlock.copy(isRtl = true))
                                            }) {
                                                Icon(Icons.Default.AlignHorizontalRight, contentDescription = null, modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(onClick = { 
                                                viewModel.updateBlock(activeBlockIndex, activeBlock.copy(isRtl = false))
                                            }) {
                                                Icon(Icons.Default.AlignHorizontalLeft, contentDescription = null, modifier = Modifier.size(18.dp))
                                            }
                                            IconButton(onClick = { 
                                                viewModel.updateBlock(activeBlockIndex, activeBlock.copy(isRtl = null))
                                            }) {
                                                Icon(Icons.Default.Autorenew, contentDescription = null, modifier = Modifier.size(18.dp))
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
                                                    imageVector = Icons.Default.ArrowUpward, 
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
                                                    imageVector = Icons.Default.ArrowDownward, 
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
                                                Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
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
            Triple("PARAGRAPH", Translations.get("paragraph", isFarsi), Icons.Default.Notes),
            Triple("H1", Translations.get("h1", isFarsi), Icons.Default.TextIncrease),
            Triple("H2", Translations.get("h2", isFarsi), Icons.Default.Title),
            Triple("H3", Translations.get("h3", isFarsi), Icons.Default.Subtitles),
            Triple("BULLET_LIST", Translations.get("bullet_list", isFarsi), Icons.Default.FormatListNumbered),
            Triple("NUMBER_LIST", Translations.get("numbered_list", isFarsi), Icons.Default.FormatListBulleted),
            Triple("BLOCKQUOTE", Translations.get("blockquote", isFarsi), Icons.Default.FormatQuote),
            Triple("CODE", Translations.get("code_block", isFarsi), Icons.Default.Terminal),
            Triple("TABLE", Translations.get("table", isFarsi), Icons.Default.TableChart),
            Triple("IMAGE", Translations.get("image", isFarsi), Icons.Default.Image),
            Triple("DIVIDER", Translations.get("divider", isFarsi), Icons.Default.LineStyle)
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
                        Icon(Icons.Default.InsertDriveFile, contentDescription = null)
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
                        Icon(Icons.Default.TextSnippet, contentDescription = null)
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

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onFocus() }
            .border(
                width = if (isFocused) 1.5.dp else 0.dp,
                color = if (isFocused) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else Color.Transparent,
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
                        modifier = Modifier.fillMaxWidth().testTag("block_input_h1").onFocusChanged { if (it.isFocused) onFocus() },
                        textStyle = MaterialTheme.typography.headlineLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = defaultAlignment,
                            letterSpacing = 0.sp
                        )
                    )
                }
                "H2" -> {
                    BasicTextField(
                        value = block.content,
                        onValueChange = onContentChange,
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) onFocus() },
                        textStyle = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = defaultAlignment,
                            letterSpacing = 0.sp
                        )
                    )
                }
                "H3" -> {
                    BasicTextField(
                        value = block.content,
                        onValueChange = onContentChange,
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) onFocus() },
                        textStyle = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = defaultAlignment,
                            letterSpacing = 0.sp
                        )
                    )
                }
                "BULLET_LIST" -> {
                    val primaryColor = MaterialTheme.colorScheme.primary
                    BasicTextField(
                        value = block.content,
                        onValueChange = onContentChange,
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) onFocus() },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = defaultAlignment,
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
                        modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) onFocus() },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = defaultAlignment,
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { if (it.isFocused) onFocus() },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                fontStyle = FontStyle.Italic,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = defaultAlignment,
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
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Text(codeLanguage, color = MaterialTheme.colorScheme.primary, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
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
                                modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) onFocus() },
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
                        } catch (e: Exception) {
                            JSONObject("""{"cells":[["",""],["",""]]}""")
                        }
                    }

                    TableBlockEditor(
                        tblData = tblData,
                        isFarsi = isFarsi,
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
                            if (!destFile.parentFile.exists()) destFile.parentFile.mkdirs()
                            try {
                                context.contentResolver.openInputStream(it)?.use { input ->
                                    FileOutputStream(destFile).use { output ->
                                        input.copyTo(output)
                                    }
                                }
                                onContentChange(destFile.absolutePath)
                            } catch (e: Exception) {
                                e.printStackTrace()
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
                                    .clickable { onFocus() }
                            )
                        } else {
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
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(Translations.get("select_image", isFarsi), fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        BasicTextField(
                            value = block.meta ?: "",
                            onValueChange = onMetaChange,
                            modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) onFocus() },
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = defaultAlignment,
                                letterSpacing = 0.sp
                            ),
                            decorationBox = { innerTextField ->
                                Box(modifier = Modifier.fillMaxWidth()) {
                                    if ((block.meta ?: "").isEmpty()) {
                                        Text(
                                            text = Translations.get("image_caption", isFarsi),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                                            textAlign = defaultAlignment,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                    innerTextField()
                                }
                            }
                        )
                    }
                }
                else -> { // DEFAULT PARAGRAPH
                    BasicTextField(
                        value = block.content,
                        onValueChange = onContentChange,
                        modifier = Modifier.fillMaxWidth().testTag("block_input_paragraph").onFocusChanged { if (it.isFocused) onFocus() },
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = defaultAlignment,
                            letterSpacing = 0.sp
                        ),
                        decorationBox = { innerTextField ->
                            Box(modifier = Modifier.fillMaxWidth()) {
                                if (block.content.isEmpty()) {
                                    Text(
                                        text = "متن بند یا شعر...",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f),
                                        textAlign = defaultAlignment,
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

@Composable
fun TableBlockEditor(
    tblData: JSONObject,
    isFarsi: Boolean,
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
        } catch (e: Exception) {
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
            .clickable { onFocus() }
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
                            textStyle = TextStyle(fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface),
                            modifier = Modifier.fillMaxWidth().onFocusChanged { if (it.isFocused) onFocus() }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Table controllers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = {
                    // Add Row
                    val newRow = mutableListOf<String>()
                    repeat(colCount) { newRow.add("") }
                    rows.add(newRow)
                    saveTableChanges(rows, onTableDataChange)
                },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(Translations.get("table_add_row", isFarsi), fontSize = 11.sp)
            }
            TextButton(
                onClick = {
                    // Add Col
                    for (row in rows) {
                        row.add("")
                    }
                    saveTableChanges(rows, onTableDataChange)
                },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(Translations.get("table_add_col", isFarsi), fontSize = 11.sp)
            }
            TextButton(
                onClick = {
                    // Delete last Row
                    if (rows.size > 1) {
                        rows.removeLast()
                        saveTableChanges(rows, onTableDataChange)
                    }
                },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(Translations.get("table_del_row", isFarsi), fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
            }
            TextButton(
                onClick = {
                    // Delete last Col
                    if (colCount > 1) {
                        for (row in rows) {
                            row.removeLast()
                        }
                        saveTableChanges(rows, onTableDataChange)
                    }
                },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(Translations.get("table_del_col", isFarsi), fontSize = 11.sp, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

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
