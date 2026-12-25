package ir.mmd.androidDev.poemNotebook.ui.editor

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import ir.mmd.androidDev.poemNotebook.ui.components.AppSheet
import ir.mmd.androidDev.poemNotebook.ui.components.ColorDot
import ir.mmd.androidDev.poemNotebook.ui.components.forUserText
import ir.mmd.androidDev.poemNotebook.ui.theme.AppPalette
import ir.mmd.androidDev.poemNotebook.ui.translation.Translations
import ir.mmd.androidDev.poemNotebook.ui.utils.shareDir
import ir.mmd.androidDev.poemNotebook.ui.utils.shareFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Preview of the poem as a framed picture in a chosen color, ready to send to any app. */
@Composable
fun ShareImageSheet(title: String, context: BlockContext, onDismiss: () -> Unit) {
    fun tr(key: String) = Translations.get(key, context.isFarsi)
    val styles = remember {
        AppPalette.entries.filter { it != AppPalette.DYNAMIC }.flatMap { listOf(it to false, it to true) }
    }
    var selected by remember { mutableStateOf(styles.first()) }
    var failed by remember { mutableStateOf(false) }
    val layer = rememberGraphicsLayer()
    val scope = rememberCoroutineScope()
    val androidContext = LocalContext.current

    AppSheet(onDismiss = onDismiss, title = tr("share_image")) {
        Row(Modifier.padding(horizontal = 8.dp).padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            styles.filter { it.second == selected.second }.forEach { style ->
                val scheme = if (style.second) style.first.dark else style.first.light
                ColorDot(scheme.primaryContainer, style == selected, "card_${style.first.key}", onClick = { selected = style })
            }
            val other = selected.first to !selected.second
            ColorDot(if (other.second) other.first.dark.surface else other.first.light.surface, false, "card_toggle_dark", onClick = { selected = other })
        }
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .drawWithContent {
                    layer.record { this@drawWithContent.drawContent() }
                    drawLayer(layer)
                }
        ) {
            PoemCard(title, context, if (selected.second) selected.first.dark else selected.first.light, selected.second)
        }
        if (failed) Text(tr("share_image_failed"), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(8.dp))
        Button(
            onClick = {
                scope.launch {
                    try {
                        val bitmap = layer.toImageBitmap().asAndroidBitmap()
                        val file = withContext(Dispatchers.IO) {
                            File(shareDir(androidContext), "poem.png").apply {
                                outputStream().use { bitmap.copy(Bitmap.Config.ARGB_8888, false).compress(Bitmap.CompressFormat.PNG, 100, it) }
                            }
                        }
                        shareFile(androidContext, file, "image/png")
                    } catch (e: Exception) {
                        e.printStackTrace()
                        failed = true
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
        ) {
            Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
            Text(tr("share"))
        }
    }
}

@Composable
private fun PoemCard(title: String, context: BlockContext, scheme: androidx.compose.material3.ColorScheme, dark: Boolean) {
    MaterialTheme(colorScheme = scheme, typography = MaterialTheme.typography) {
        val card = BlockContext(
            editor = context.editor, isEditing = false, isFarsi = context.isFarsi, font = context.font, scale = context.scale * 0.85f,
            colors = RichColors(dark, scheme.primary, scheme.surfaceContainerHighest), onImageClick = {}
        )
        Surface(color = scheme.surface, contentColor = scheme.onSurface, modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier
                    .padding(14.dp)
                    .border(1.dp, scheme.tertiary, RoundedCornerShape(16.dp))
                    .padding(horizontal = 20.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (title.isNotBlank()) {
                    Text(
                        title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = context.font.family, lineHeight = MaterialTheme.typography.headlineSmall.fontSize * context.font.lineHeight).forUserText(),
                        color = scheme.primary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Ornament(Modifier.padding(bottom = 8.dp), scheme.tertiary)
                }
                context.editor.blocks.forEachIndexed { index, block -> BlockView(card, block, index) }
            }
        }
    }
}
