package ir.mmd.androidDev.poemNotebook.ui.editor

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.automirrored.rounded.Notes
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FormatAlignCenter
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.FormatAlignRight
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatClear
import androidx.compose.material.icons.rounded.FormatColorText
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.FormatStrikethrough
import androidx.compose.material.icons.rounded.FormatTextdirectionLToR
import androidx.compose.material.icons.rounded.FormatTextdirectionRToL
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import ir.mmd.androidDev.poemNotebook.data.model.BlockType
import ir.mmd.androidDev.poemNotebook.data.richtext.InlineStyle
import ir.mmd.androidDev.poemNotebook.ui.components.ColorDot
import ir.mmd.androidDev.poemNotebook.ui.theme.Accents
import ir.mmd.androidDev.poemNotebook.ui.theme.LocalDarkTheme
import ir.mmd.androidDev.poemNotebook.ui.translation.Translations

private enum class Panel { NONE, INSERT, TYPE, COLOR, BLOCK }

fun blockIcon(type: String): ImageVector = when (type) {
    BlockType.H1, BlockType.H2, BlockType.H3 -> Icons.Rounded.Title
    BlockType.VERSE -> Icons.Rounded.AutoStories
    BlockType.BULLET_LIST -> Icons.AutoMirrored.Rounded.FormatListBulleted
    BlockType.NUMBER_LIST -> Icons.Rounded.FormatListNumbered
    BlockType.CHECKLIST -> Icons.Rounded.Checklist
    BlockType.BLOCKQUOTE -> Icons.Rounded.FormatQuote
    BlockType.CALLOUT -> Icons.Rounded.Lightbulb
    BlockType.CODE -> Icons.Rounded.Terminal
    BlockType.TABLE -> Icons.Rounded.TableChart
    BlockType.IMAGE -> Icons.Rounded.Image
    BlockType.DIVIDER -> Icons.Rounded.HorizontalRule
    else -> Icons.AutoMirrored.Rounded.Notes
}

private val textTypes = listOf(
    BlockType.PARAGRAPH, BlockType.VERSE, BlockType.H1, BlockType.H2, BlockType.H3, BlockType.BULLET_LIST,
    BlockType.NUMBER_LIST, BlockType.CHECKLIST, BlockType.BLOCKQUOTE, BlockType.CALLOUT, BlockType.CODE
)

/**
 * All editing tools, right above the keyboard. Options open as a panel inside the bar instead of a menu
 * or sheet, because those would take the focus away and close the keyboard.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun EditorToolbar(editor: NoteEditor, isFarsi: Boolean, onInsertImage: () -> Unit, onEditLink: () -> Unit, modifier: Modifier = Modifier) {
    fun tr(key: String) = Translations.get(key, isFarsi)
    var panel by rememberSaveable { mutableStateOf(Panel.NONE) }
    val toggle: (Panel) -> Unit = { panel = if (panel == it) Panel.NONE else it }
    val block = editor.focusedBlock
    val canFormat = block != null && BlockType.isRich(block.type)
    val styles = editor.activeStyles
    val motion = MaterialTheme.motionScheme

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 3.dp,
        modifier = modifier.testTag("editor_toolbar")
    ) {
        Column(Modifier.animateContentSize(motion.defaultSpatialSpec())) {
            AnimatedContent(
                targetState = panel,
                transitionSpec = { fadeIn(motion.fastEffectsSpec()) togetherWith fadeOut(motion.fastEffectsSpec()) },
                label = "panel"
            ) { shown ->
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    when (shown) {
                        Panel.NONE -> Unit
                        Panel.INSERT -> TypeChips(textTypes + listOf(BlockType.TABLE, BlockType.IMAGE, BlockType.DIVIDER), null, "insert", ::tr) { type ->
                            panel = Panel.NONE
                            if (type == BlockType.IMAGE) onInsertImage() else editor.insertBlock(type)
                        }
                        Panel.TYPE -> TypeChips(textTypes, block?.type, "type", ::tr) { type ->
                            panel = Panel.NONE
                            block?.let { editor.setType(it.uid, type) }
                        }
                        Panel.COLOR -> ColorPanel(editor, styles, ::tr)
                        Panel.BLOCK -> if (block != null) BlockPanel(editor, block, ::tr) { panel = Panel.NONE }
                    }
                }
            }

            Row(Modifier.padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                FilledIconToggleButton(
                    checked = panel == Panel.INSERT,
                    onCheckedChange = { toggle(Panel.INSERT) },
                    shapes = IconButtonDefaults.toggleableShapes(),
                    colors = IconButtonDefaults.filledIconToggleButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("tool_insert")
                ) { Icon(Icons.Rounded.Add, contentDescription = tr("add_block")) }

                Row(
                    Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Tool(blockIcon(block?.type ?: BlockType.PARAGRAPH), tr("block_type"), "tool_type", panel == Panel.TYPE, block != null && BlockType.isText(block.type)) { toggle(Panel.TYPE) }
                    Tool(Icons.Rounded.Tune, tr("block_options"), "tool_block", panel == Panel.BLOCK, block != null) { toggle(Panel.BLOCK) }
                    VerticalDivider(
                        Modifier
                            .padding(horizontal = 4.dp)
                            .size(1.dp, 24.dp)
                    )
                    Tool(Icons.Rounded.FormatBold, tr("bold"), "tool_bold", InlineStyle.BOLD in styles, canFormat) { editor.toggleStyle(InlineStyle.BOLD) }
                    Tool(Icons.Rounded.FormatItalic, tr("italic"), "tool_italic", InlineStyle.ITALIC in styles, canFormat) { editor.toggleStyle(InlineStyle.ITALIC) }
                    Tool(Icons.Rounded.FormatUnderlined, tr("underline"), "tool_underline", InlineStyle.UNDERLINE in styles, canFormat) { editor.toggleStyle(InlineStyle.UNDERLINE) }
                    Tool(
                        Icons.Rounded.FormatColorText, tr("text_color"), "tool_color",
                        panel == Panel.COLOR || styles.any { it.startsWith(InlineStyle.COLOR) || it.startsWith(InlineStyle.HIGHLIGHT) }, canFormat
                    ) { toggle(Panel.COLOR) }
                    Tool(Icons.Rounded.FormatStrikethrough, tr("strikethrough"), "tool_strike", InlineStyle.STRIKE in styles, canFormat) { editor.toggleStyle(InlineStyle.STRIKE) }
                    Tool(
                        Icons.Rounded.Link, tr("link"), "tool_link", styles.any { it.startsWith(InlineStyle.LINK) },
                        canFormat && (!editor.selection.collapsed || styles.any { it.startsWith(InlineStyle.LINK) })
                    ) { onEditLink() }
                    Tool(Icons.Rounded.Code, tr("inline_code"), "tool_code", InlineStyle.CODE in styles, canFormat) { editor.toggleStyle(InlineStyle.CODE) }
                    Tool(Icons.Rounded.FormatClear, tr("clear_formatting"), "tool_clear", false, canFormat && styles.isNotEmpty()) { editor.clearFormatting() }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Tool(icon: ImageVector, label: String, tag: String, checked: Boolean, enabled: Boolean, onClick: () -> Unit) {
    IconToggleButton(
        checked = checked,
        onCheckedChange = { onClick() },
        enabled = enabled,
        shapes = IconButtonDefaults.toggleableShapes(),
        colors = IconButtonDefaults.iconToggleButtonColors(
            checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer
        ),
        modifier = Modifier.testTag(tag)
    ) { Icon(icon, contentDescription = label) }
}

@Composable
private fun PanelLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 12.dp)
    )
}

@Composable
private fun TypeChips(types: List<String>, selected: String?, tag: String, tr: (String) -> String, onPick: (String) -> Unit) {
    PanelLabel(tr(if (tag == "insert") "add_block" else "block_type"))
    FlowRow(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        types.forEach { type ->
            FilterChip(
                selected = type == selected,
                onClick = { onPick(type) },
                label = { Text(tr("block_$type")) },
                leadingIcon = { Icon(blockIcon(type), contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("${tag}_$type")
            )
        }
    }
}

@Composable
private fun ColorPanel(editor: NoteEditor, styles: Set<String>, tr: (String) -> String) {
    val dark = LocalDarkTheme.current
    listOf(InlineStyle.COLOR to "text_color", InlineStyle.HIGHLIGHT to "highlight").forEach { (group, label) ->
        PanelLabel(tr(label))
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            InlineStyle.PALETTE.forEach { key ->
                val style = group + key
                ColorDot(
                    color = if (group == InlineStyle.COLOR) Accents.content(key, dark) else Accents.container(key, dark),
                    selected = style in styles,
                    description = "${label}_$key",
                    onClick = { editor.toggleStyle(style) }
                ) {
                    if (group == InlineStyle.HIGHLIGHT) {
                        Icon(Icons.Rounded.BorderColor, contentDescription = tr("color_$key"), tint = Accents.content(key, dark), modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Suppress("DEPRECATION") // left has to stay left here, so the mirrored icons would be wrong
@Composable
private fun BlockPanel(editor: NoteEditor, block: EditorBlock, tr: (String) -> String, onDone: () -> Unit) {
    val uid = block.uid
    val dark = LocalDarkTheme.current
    PanelLabel(tr("block_options"))
    FlowRow(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), itemVerticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { editor.moveBlock(uid, -1) }, enabled = editor.canMove(uid, -1), modifier = Modifier.testTag("block_up")) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = tr("move_up"))
        }
        IconButton(onClick = { editor.moveBlock(uid, 1) }, enabled = editor.canMove(uid, 1), modifier = Modifier.testTag("block_down")) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = tr("move_down"))
        }
        IconButton(onClick = { editor.duplicateBlock(uid) }, modifier = Modifier.testTag("block_duplicate")) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = tr("duplicate"))
        }
        IconButton(
            onClick = {
                onDone()
                editor.deleteBlock(uid)
            },
            modifier = Modifier.testTag("block_delete")
        ) { Icon(Icons.Rounded.Delete, contentDescription = tr("delete"), tint = MaterialTheme.colorScheme.error) }
    }
    if (BlockType.isRich(block.type)) {
        FlowRow(Modifier.padding(horizontal = 12.dp).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            listOf(
                Triple("RIGHT", Icons.Rounded.FormatAlignRight, "align_right"),
                Triple("CENTER", Icons.Rounded.FormatAlignCenter, "align_center"),
                Triple("LEFT", Icons.Rounded.FormatAlignLeft, "align_left")
            ).forEach { (value, icon, label) ->
                // Tapping the active one goes back to automatic
                Tool(icon, tr(label), label, block.alignment == value, true) { editor.setAlignment(uid, if (block.alignment == value) null else value) }
            }
            Tool(Icons.Rounded.FormatTextdirectionRToL, tr("manual_rtl"), "dir_rtl", block.isRtl == true, true) { editor.setDirection(uid, if (block.isRtl == true) null else true) }
            Tool(Icons.Rounded.FormatTextdirectionLToR, tr("manual_ltr"), "dir_ltr", block.isRtl == false, true) { editor.setDirection(uid, if (block.isRtl == false) null else false) }
        }
    }
    if (block.type == BlockType.CALLOUT) {
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Accents.keys.forEach { key ->
                ColorDot(Accents.container(key, dark), (block.meta ?: "amber") == key, "callout_$key", onClick = { editor.setMeta(uid, key) })
            }
        }
    }
    if (block.type == BlockType.CODE) {
        FlowRow(Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("kotlin", "java", "python", "html", "css", "javascript", "bash", "sql").forEach { language ->
                FilterChip(
                    selected = block.meta == language,
                    onClick = { editor.setMeta(uid, if (block.meta == language) null else language) },
                    label = { Text(language) }
                )
            }
        }
    }
}
