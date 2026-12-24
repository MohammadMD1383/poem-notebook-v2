package ir.mmd.androidDev.poemNotebook.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import ir.mmd.androidDev.poemNotebook.data.model.BlockType
import ir.mmd.androidDev.poemNotebook.data.richtext.RichText
import ir.mmd.androidDev.poemNotebook.data.utils.DateUtils
import ir.mmd.androidDev.poemNotebook.data.utils.MediaFiles
import ir.mmd.androidDev.poemNotebook.data.utils.TableCodec
import ir.mmd.androidDev.poemNotebook.data.utils.TextNormalizer
import ir.mmd.androidDev.poemNotebook.ui.theme.Accents
import ir.mmd.androidDev.poemNotebook.ui.theme.ReaderFont
import ir.mmd.androidDev.poemNotebook.ui.translation.Translations

/** What every block needs to draw itself. */
class BlockContext(
    val editor: NoteEditor,
    val isEditing: Boolean,
    val isFarsi: Boolean,
    val font: ReaderFont,
    val scale: Float,
    val colors: RichColors,
    val onImageClick: (EditorBlock) -> Unit
) {
    fun tr(key: String) = Translations.get(key, isFarsi)
}

@Composable
private fun blockStyle(context: BlockContext, type: String): TextStyle {
    val base = MaterialTheme.typography.bodyLarge
    val size = when (type) {
        BlockType.H1 -> 28.sp
        BlockType.H2 -> 23.sp
        BlockType.H3 -> 19.sp
        BlockType.CODE -> 14.sp
        else -> 17.sp
    } * context.scale
    return if (type == BlockType.CODE) {
        base.copy(fontFamily = FontFamily.Monospace, fontSize = size, lineHeight = size * 1.5f, textDirection = TextDirection.Ltr, color = MaterialTheme.colorScheme.onSurface)
    } else {
        base.copy(
            fontFamily = context.font.family,
            fontSize = size,
            lineHeight = size * if (type in BlockType.HEADINGS) context.font.lineHeight * 0.85f else context.font.lineHeight,
            fontWeight = if (type in BlockType.HEADINGS) FontWeight.Bold else FontWeight.Normal,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun BlockView(context: BlockContext, block: EditorBlock, index: Int, modifier: Modifier = Modifier) {
    val editor = context.editor
    val isRtl = remember(block, context.isFarsi) { block.type != BlockType.CODE && block.isRtl(context.isFarsi) }
    val align = when (block.alignment) {
        "LEFT" -> TextAlign.Left
        "CENTER" -> TextAlign.Center
        "RIGHT" -> TextAlign.Right
        else -> TextAlign.Start
    }
    val isSelected = context.isEditing && editor.focusedUid == block.uid && !BlockType.isText(block.type)
    val select = Modifier.clickable(enabled = context.isEditing, interactionSource = null, indication = null) {
        editor.onFocused(block.uid, TextRange.Zero)
    }

    CompositionLocalProvider(LocalLayoutDirection provides if (isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr) {
        val style = blockStyle(context, block.type).copy(
            textAlign = align,
            textDirection = if (isRtl) TextDirection.Rtl else TextDirection.Ltr
        )
        Box(
            modifier
                .fillMaxWidth()
                .testTag("block_$index")
                .then(if (isSelected) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)) else Modifier)
                .then(if (!BlockType.isText(block.type)) select else Modifier)
        ) {
            when (block.type) {
                BlockType.VERSE -> VerseBlock(context, block, style)
                in BlockType.LISTS -> ListBlock(context, block, style)
                BlockType.BLOCKQUOTE -> Row(
                    Modifier
                        .height(IntrinsicSize.Min)
                        .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    Box(
                        Modifier
                            .fillMaxHeight()
                            .width(4.dp)
                            .background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(2.dp))
                    )
                    Spacer(Modifier.width(16.dp))
                    BlockText(context, block, style, context.tr("placeholder_quote"), Modifier.weight(1f))
                }

                BlockType.CALLOUT -> {
                    val tone = block.meta?.takeIf { it in Accents.keys } ?: "amber"
                    Row(
                        Modifier
                            .background(Accents.container(tone, context.colors.dark), RoundedCornerShape(20.dp))
                            .padding(16.dp)
                    ) {
                        Icon(
                            Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = Accents.content(tone, context.colors.dark),
                            modifier = Modifier.padding(top = 4.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        BlockText(context, block, style, context.tr("placeholder_callout"), Modifier.weight(1f))
                    }
                }

                BlockType.CODE -> Column(
                    Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, RoundedCornerShape(16.dp))
                        .padding(16.dp)
                ) {
                    if (!block.meta.isNullOrBlank()) {
                        Text(block.meta, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(bottom = 8.dp))
                    }
                    BlockText(context, block, style, context.tr("code_block"), Modifier.fillMaxWidth())
                }

                BlockType.TABLE -> TableBlock(context, block)
                BlockType.IMAGE -> ImageBlock(context, block)
                BlockType.DIVIDER -> Ornament(Modifier.padding(vertical = 12.dp))
                else -> {
                    val placeholder = when {
                        block.type in BlockType.HEADINGS -> context.tr(block.type.lowercase())
                        index == 0 && editor.blocks.size == 1 -> context.tr("placeholder_first")
                        editor.focusedUid == block.uid -> context.tr("placeholder_paragraph")
                        else -> ""
                    }
                    BlockText(context, block, style, placeholder, Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** The text of a block: a field while editing, selectable text with working links while reading. */
@Composable
private fun BlockText(
    context: BlockContext,
    block: EditorBlock,
    style: TextStyle,
    placeholder: String,
    modifier: Modifier = Modifier,
    onTextLayout: (TextLayoutResult) -> Unit = {}
) {
    val editor = context.editor
    if (!context.isEditing) {
        SelectionContainer(modifier) {
            Text(
                remember(block.rich, context.colors) { block.rich.toAnnotatedString(context.colors, clickableLinks = true) },
                style = style,
                onTextLayout = onTextLayout,
                modifier = Modifier.fillMaxWidth()
            )
        }
        return
    }
    RichTextField(
        rich = block.rich,
        colors = context.colors,
        style = style,
        placeholder = placeholder,
        request = editor.focusRequest?.takeIf { it.uid == block.uid },
        onRequestDone = editor::consumeFocusRequest,
        onChange = { text, selection -> editor.onTextChange(block.uid, text, selection) },
        onFocused = { editor.onFocused(block.uid, it) },
        onBackspaceAtStart = { editor.onBackspaceAtStart(block.uid) },
        onTextLayout = onTextLayout,
        modifier = modifier.testTag("block_input")
    )
}

// --- Couplets ---

/**
 * Both hemistichs side by side when they fit on one line, otherwise the classic step layout: the first
 * from the start edge, the second towards the end edge.
 */
@Composable
private fun VerseBlock(context: BlockContext, block: EditorBlock, style: TextStyle) {
    val editor = context.editor
    val (firstEnd, secondStart) = editor.verseBreak(block)
    val first = block.rich.slice(0, firstEnd)
    val second = block.rich.slice(secondStart, block.text.length)
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current

    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val gap = 24.dp
        val half = with(density) { ((maxWidth - gap) / 2).roundToPx() }
        val sideBySide = remember(first.text, second.text, style, half) {
            // Leave room for the next few letters, so the layout does not flip while typing
            listOf(first, second).all { measurer.measure(it.text, style, maxLines = 1, softWrap = false).size.width <= half * 0.96f }
        }
        val field: @Composable (Int, RichText, TextAlign, Modifier) -> Unit = { part, rich, align, modifier ->
            val partStyle = style.copy(textAlign = if (block.alignment == null) align else style.textAlign)
            if (context.isEditing) {
                RichTextField(
                    rich = rich,
                    colors = context.colors,
                    style = partStyle,
                    placeholder = context.tr(if (part == 0) "placeholder_verse_1" else "placeholder_verse_2"),
                    request = editor.focusRequest?.takeIf { it.uid == block.uid }?.let { request ->
                        val requestPart = if (request.selection.start > firstEnd) 1 else 0
                        val offset = if (part == 0) 0 else firstEnd + 1
                        request.takeIf { requestPart == part }
                            ?.copy(selection = TextRange(maxOf(0, request.selection.start - offset), maxOf(0, request.selection.end - offset)))
                    },
                    onRequestDone = editor::consumeFocusRequest,
                    onChange = { text, selection -> editor.onVerseChange(block.uid, part, text, selection) },
                    onFocused = {
                        val offset = if (part == 0) 0 else firstEnd + 1
                        editor.onFocused(block.uid, TextRange(it.start + offset, it.end + offset))
                    },
                    onBackspaceAtStart = { editor.onVerseBackspaceAtStart(block.uid, part) },
                    modifier = modifier.testTag("verse_input_$part")
                )
            } else {
                SelectionContainer(modifier) {
                    Text(rich.toAnnotatedString(context.colors, clickableLinks = true), style = partStyle, modifier = Modifier.fillMaxWidth())
                }
            }
        }
        // One Layout for both arrangements: swapping a Row for a Column would drop the cursor mid-word
        Layout(content = {
            Box { field(0, first, if (sideBySide) TextAlign.Center else TextAlign.Start, Modifier) }
            Box { field(1, second, if (sideBySide) TextAlign.Center else TextAlign.End, Modifier) }
        }) { measurables, constraints ->
            val width = if (sideBySide) half else constraints.maxWidth - gap.roundToPx()
            val parts = measurables.map { it.measure(Constraints.fixedWidth(width.coerceAtLeast(0))) }
            val height = if (sideBySide) parts.maxOf { it.height } else parts.sumOf { it.height }
            layout(constraints.maxWidth, height) {
                parts[0].placeRelative(0, 0)
                parts[1].placeRelative(constraints.maxWidth - width, if (sideBySide) 0 else parts[0].height)
            }
        }
    }
}

// --- Lists ---

/** Bullets, numbers and tick boxes sit in their own column, so wrapped lines stay neatly indented. */
@Composable
private fun ListBlock(context: BlockContext, block: EditorBlock, style: TextStyle) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val lineStarts = remember(block.text) {
        listOf(0) + block.text.indices.filter { block.text[it] == '\n' }.map { it + 1 }
    }
    val firstNumber = block.meta?.toIntOrNull() ?: 1
    val color = MaterialTheme.colorScheme.primary
    val shown = if (block.type == BlockType.CHECKLIST) struckOut(context, block, lineStarts) else block

    Row {
        val current = layout?.takeIf { it.layoutInput.text.text == block.text }
        Layout(
            modifier = Modifier.width(if (block.type == BlockType.CHECKLIST) 40.dp else 32.dp),
            content = {
                lineStarts.forEachIndexed { line, _ ->
                    when (block.type) {
                        BlockType.CHECKLIST -> {
                            val checked = context.editor.isChecked(block, line)
                            Icon(
                                if (checked) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                                contentDescription = context.tr(if (checked) "checked" else "unchecked"),
                                tint = if (checked) color else MaterialTheme.colorScheme.outline,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { context.editor.toggleCheck(block.uid, line) }
                                    .testTag("check_$line")
                            )
                        }

                        BlockType.NUMBER_LIST -> Text(
                            DateUtils.localizeDigits("${firstNumber + line}.", TextNormalizer.isRtl(block.text) ?: context.isFarsi),
                            style = style.copy(textAlign = TextAlign.Start, color = color, fontWeight = FontWeight.Bold),
                            maxLines = 1,
                            softWrap = false
                        )

                        else -> Box(
                            Modifier
                                .size(7.dp)
                                .background(color, RoundedCornerShape(2.dp))
                        )
                    }
                }
            }
        ) { measurables, constraints ->
            val markers = measurables.map { it.measure(Constraints()) }
            val tops = lineStarts.map { offset ->
                val line = current?.getLineForOffset(offset)
                if (line == null) null else (current.getLineTop(line) + current.getLineBottom(line)) / 2
            }
            val fallback = markers.maxOfOrNull { it.height } ?: 0
            layout(constraints.maxWidth, current?.size?.height ?: fallback) {
                markers.forEachIndexed { i, marker -> tops[i]?.let { marker.placeRelative(4, (it - marker.height / 2f).toInt()) } }
            }
        }
        BlockText(context, shown, style, context.tr("placeholder_list"), Modifier.weight(1f)) { layout = it }
    }
}

/** Finished items are crossed out on screen only: the stored formatting stays as it is. */
private fun struckOut(context: BlockContext, block: EditorBlock, lineStarts: List<Int>): EditorBlock {
    var rich = block.rich
    lineStarts.forEachIndexed { line, start ->
        val end = lineStarts.getOrNull(line + 1)?.minus(1) ?: block.text.length
        if (context.editor.isChecked(block, line) && start < end) {
            rich = rich.apply(start, end, ir.mmd.androidDev.poemNotebook.data.richtext.InlineStyle.STRIKE)
        }
    }
    return block.copy(rich = rich)
}

// --- Tables ---

@Composable
private fun TableBlock(context: BlockContext, block: EditorBlock) {
    val rows = remember(block.text) { TableCodec.decodeOrNull(block.text) }
    if (rows == null) {
        Text(block.text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(8.dp))
        return
    }
    val editor = context.editor
    val colors = MaterialTheme.colorScheme
    val columns = rows.first().size
    fun save(changed: List<List<String>>) = editor.setContent(block.uid, TableCodec.encode(changed))

    Column(Modifier.padding(4.dp)) {
        BoxWithConstraints {
            val cellWidth = maxOf(104.dp, (maxWidth - 2.dp) / columns)
            Column(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .clip(RoundedCornerShape(12.dp))
                    .border(1.dp, colors.outlineVariant, RoundedCornerShape(12.dp))
            ) {
                rows.forEachIndexed { r, row ->
                    if (r > 0) HorizontalDivider(Modifier.width(cellWidth * columns), color = colors.outlineVariant)
                    Row(
                        Modifier
                            .height(IntrinsicSize.Min)
                            .background(if (r == 0) colors.surfaceContainerHigh else Color.Transparent)
                    ) {
                        row.forEachIndexed { c, cell ->
                            Box(
                                Modifier
                                    .width(cellWidth)
                                    .fillMaxHeight()
                                    .drawBehind {
                                        // Only the line between two cells, the outer frame is drawn once around the table
                                        val x = if (layoutDirection == LayoutDirection.Rtl) size.width else 0f
                                        if (c > 0) drawLine(colors.outlineVariant, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                val style = MaterialTheme.typography.bodyMedium.copy(
                                    color = colors.onSurface,
                                    fontWeight = if (r == 0) FontWeight.Bold else FontWeight.Normal,
                                    fontFamily = context.font.family,
                                    lineHeight = MaterialTheme.typography.bodyMedium.fontSize * context.font.lineHeight,
                                    textDirection = TextDirection.Content
                                )
                                if (context.isEditing) {
                                    BasicTextField(
                                        value = cell,
                                        onValueChange = { text ->
                                            save(rows.mapIndexed { i, old -> if (i == r) old.mapIndexed { j, v -> if (j == c) text else v } else old })
                                        },
                                        textStyle = style,
                                        cursorBrush = SolidColor(colors.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 24.dp)
                                            .testTag("cell_${r}_$c")
                                            .then(Modifier.onFocusedDo { editor.onFocused(block.uid, TextRange.Zero) })
                                    )
                                } else {
                                    Text(cell, style = style)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (context.isEditing && editor.focusedUid == block.uid) {
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                TableButton(Icons.Rounded.Add, context.tr("table_add_row"), true) { save(rows + listOf(List(columns) { "" })) }
                TableButton(Icons.Rounded.Add, context.tr("table_add_col"), true) { save(rows.map { it + "" }) }
                TableButton(Icons.Rounded.Remove, context.tr("table_del_row"), rows.size > 1) { save(rows.dropLast(1)) }
                TableButton(Icons.Rounded.Remove, context.tr("table_del_col"), columns > 1) { save(rows.map { it.dropLast(1) }) }
            }
        }
    }
}

@Composable
private fun TableButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    TextButton(onClick = onClick, enabled = enabled) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(4.dp))
        Text(label)
    }
}

// --- Pictures ---

@Composable
private fun ImageBlock(context: BlockContext, block: EditorBlock) {
    val androidContext = LocalContext.current
    val file = remember(block.text) { MediaFiles.resolve(androidContext, block.text) }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        if (file != null) {
            AsyncImage(
                model = file,
                contentDescription = block.meta?.ifBlank { null } ?: context.tr("image"),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 80.dp, max = 480.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable {
                        if (context.isEditing) context.editor.onFocused(block.uid, TextRange.Zero) else context.onImageClick(block)
                    }
            )
        } else {
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(colors.surfaceContainerHighest, RoundedCornerShape(20.dp))
                    .padding(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(Icons.Rounded.BrokenImage, contentDescription = null, tint = colors.onSurfaceVariant)
                Text(context.tr("image_missing"), style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
            }
        }
        val captionStyle = MaterialTheme.typography.bodySmall.copy(textAlign = TextAlign.Center, color = colors.onSurfaceVariant, textDirection = TextDirection.Content)
        if (context.isEditing) {
            BasicTextField(
                value = block.meta.orEmpty(),
                onValueChange = { context.editor.setMeta(block.uid, it) },
                textStyle = captionStyle,
                cursorBrush = SolidColor(colors.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
                    .onFocusedDo { context.editor.onFocused(block.uid, TextRange.Zero) },
                decorationBox = { field ->
                    Box(contentAlignment = Alignment.Center) {
                        if (block.meta.isNullOrEmpty()) Text(context.tr("image_caption"), style = captionStyle.copy(textDecoration = TextDecoration.None))
                        field()
                    }
                }
            )
        } else if (!block.meta.isNullOrBlank()) {
            Text(
                block.meta, style = captionStyle, modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            )
        }
    }
}

/** The little diamond that separates poems in printed collections. */
@Composable
fun Ornament(modifier: Modifier = Modifier, color: Color = MaterialTheme.colorScheme.tertiary) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalDivider(Modifier.weight(1f), color = color.copy(alpha = 0.35f))
        listOf(6.dp, 10.dp, 6.dp).forEach { size ->
            Box(
                Modifier
                    .size(size)
                    .rotate(45f)
                    .background(color, RoundedCornerShape(1.dp))
            )
        }
        HorizontalDivider(Modifier.weight(1f), color = color.copy(alpha = 0.35f))
    }
}
