package ir.mmd.androidDev.poemNotebook.ui.editor

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.style.TextDecoration
import ir.mmd.androidDev.poemNotebook.data.richtext.InlineStyle
import ir.mmd.androidDev.poemNotebook.data.richtext.RichText
import ir.mmd.androidDev.poemNotebook.ui.theme.Accents

class RichColors(val dark: Boolean, val link: Color, val codeBackground: Color)

/** Formatting as Compose sees it. Links only open when [clickableLinks] is set, not while editing. */
fun RichText.toAnnotatedString(colors: RichColors, clickableLinks: Boolean = false): AnnotatedString = buildAnnotatedString {
    append(text)
    spans.forEach { span ->
        val style = when {
            span.style == InlineStyle.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
            span.style == InlineStyle.ITALIC -> SpanStyle(fontStyle = FontStyle.Italic)
            span.style == InlineStyle.UNDERLINE -> SpanStyle(textDecoration = TextDecoration.Underline)
            span.style == InlineStyle.STRIKE -> SpanStyle(textDecoration = TextDecoration.LineThrough)
            span.style == InlineStyle.CODE -> SpanStyle(fontFamily = FontFamily.Monospace, background = colors.codeBackground)
            span.style.startsWith(InlineStyle.HIGHLIGHT) ->
                SpanStyle(background = Accents.container(span.style.substringAfter(':'), colors.dark))
            span.style.startsWith(InlineStyle.COLOR) ->
                SpanStyle(color = Accents.content(span.style.substringAfter(':'), colors.dark))
            span.style.startsWith(InlineStyle.LINK) ->
                SpanStyle(color = colors.link, textDecoration = TextDecoration.Underline)
            else -> null // a style from a newer version: leave the text plain
        }
        if (clickableLinks && span.style.startsWith(InlineStyle.LINK)) {
            val address = span.style.removePrefix(InlineStyle.LINK)
            val url = if (address.contains(':')) address else "https://$address"
            addLink(LinkAnnotation.Url(url, TextLinkStyles(style)), span.start, span.end)
        } else if (style != null) {
            addStyle(style, span.start, span.end)
        }
    }
    // Of two overlapping decorations only the last one is drawn, so both have to be in one style
    val strikes = spans.filter { it.style == InlineStyle.STRIKE }
    spans.filter { it.style == InlineStyle.UNDERLINE }.forEach { a ->
        strikes.forEach { b ->
            val start = maxOf(a.start, b.start)
            val end = minOf(a.end, b.end)
            if (start < end) {
                addStyle(SpanStyle(textDecoration = TextDecoration.combine(listOf(TextDecoration.Underline, TextDecoration.LineThrough))), start, end)
            }
        }
    }
}

/**
 * A text field for one piece of a block. The caller owns text and formatting; this only keeps the cursor
 * and what the keyboard is composing. [request] moves the cursor here, with offsets into this field.
 */
@Composable
fun RichTextField(
    rich: RichText,
    colors: RichColors,
    style: TextStyle,
    placeholder: String,
    request: FocusRequest?,
    onRequestDone: (Long) -> Unit,
    onChange: (String, TextRange) -> Unit,
    onFocused: (TextRange) -> Unit,
    onBackspaceAtStart: () -> Boolean,
    modifier: Modifier = Modifier,
    onTextLayout: (TextLayoutResult) -> Unit = {}
) {
    var value by remember { mutableStateOf(TextFieldValue(rich.text)) }
    // The editor may have changed the text itself: undo, a split block, a shortcut
    val shown = if (value.text == rich.text) value else TextFieldValue(
        rich.text,
        TextRange(value.selection.start.coerceAtMost(rich.text.length), value.selection.end.coerceAtMost(rich.text.length))
    )
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(request?.token) {
        if (request == null) return@LaunchedEffect
        val length = rich.text.length
        value = TextFieldValue(rich.text, TextRange(request.selection.start.coerceIn(0, length), request.selection.end.coerceIn(0, length)))
        focusRequester.requestFocus()
        keyboard?.show()
        onRequestDone(request.token)
    }

    val annotated = remember(rich, colors) { rich.toAnnotatedString(colors) }
    BasicTextField(
        value = shown,
        onValueChange = {
            value = it
            onChange(it.text, it.selection)
        },
        textStyle = style,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        visualTransformation = { source ->
            // The field can be one step ahead of the formatting, then show it plain for that frame
            TransformedText(if (annotated.text == source.text) annotated else source, OffsetMapping.Identity)
        },
        onTextLayout = onTextLayout,
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .onFocusChanged { if (it.isFocused) onFocused(shown.selection) }
            .onPreviewKeyEvent {
                it.type == KeyEventType.KeyDown && it.key == Key.Backspace &&
                    shown.selection == TextRange.Zero && onBackspaceAtStart()
            },
        decorationBox = { field ->
            // Without the minimum width the text would shrink to its content and ignore its alignment
            Box(propagateMinConstraints = true) {
                if (rich.text.isEmpty() && placeholder.isNotEmpty()) {
                    Text(
                        placeholder,
                        style = style,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                field()
            }
        }
    )
}

fun Modifier.onFocusedDo(action: () -> Unit): Modifier = onFocusChanged { if (it.isFocused) action() }
