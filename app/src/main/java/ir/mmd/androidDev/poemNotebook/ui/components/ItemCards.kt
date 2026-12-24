package ir.mmd.androidDev.poemNotebook.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.mmd.androidDev.poemNotebook.data.database.FolderEntity
import ir.mmd.androidDev.poemNotebook.data.database.NoteEntity
import ir.mmd.androidDev.poemNotebook.data.utils.DateUtils
import ir.mmd.androidDev.poemNotebook.data.utils.Tags
import ir.mmd.androidDev.poemNotebook.ui.theme.Accents
import ir.mmd.androidDev.poemNotebook.ui.theme.LocalDarkTheme
import ir.mmd.androidDev.poemNotebook.ui.translation.Translations

/** "3 folders · 12 notes", leaving out what there is none of. */
fun countsLabel(folders: Int, notes: Int, isFarsi: Boolean): String {
    fun part(count: Int, one: String, many: String) =
        if (count == 0) null else "$count " + Translations.get(if (count == 1) one else many, isFarsi)
    val label = listOfNotNull(part(folders, "folder_one", "folder_many"), part(notes, "note_one", "note_many"))
        .joinToString(" · ")
        .ifEmpty { Translations.get("empty", isFarsi) }
    return DateUtils.localizeDigits(label, isFarsi)
}

@Composable
fun FolderCard(
    folder: FolderEntity,
    subFolders: Int,
    notes: Int,
    isFarsi: Boolean,
    shape: Shape,
    onClick: () -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = LocalDarkTheme.current
    val accent = folder.color?.let(Accents::keyOf)
    val container = accent?.let { Accents.container(it, dark) } ?: MaterialTheme.colorScheme.primaryContainer
    val content = accent?.let { Accents.content(it, dark) } ?: MaterialTheme.colorScheme.onPrimaryContainer

    Surface(
        onClick = onClick,
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .testTag("folder_item_${folder.id}")
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .background(container, RoundedCornerShape(16.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Folder, contentDescription = null, tint = content)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    folder.name,
                    style = MaterialTheme.typography.titleMedium.forUserText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    countsLabel(subFolders, notes, isFarsi),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onMenuClick, modifier = Modifier.testTag("folder_menu_${folder.id}")) {
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = Translations.get("more_options", isFarsi),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun NoteCard(
    note: NoteEntity,
    preview: String,
    date: String,
    isFarsi: Boolean,
    shape: Shape,
    onClick: () -> Unit,
    onMenuClick: () -> Unit,
    onTagClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        shape = shape,
        color = colors.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .testTag("note_item_${note.id}")
    ) {
        Row(Modifier.padding(start = 20.dp, top = 16.dp, bottom = 16.dp, end = 4.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    note.title.ifBlank { Translations.get("untitled", isFarsi) },
                    style = MaterialTheme.typography.titleMedium.forUserText(),
                    color = if (note.title.isBlank()) colors.onSurfaceVariant else colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (preview.isNotBlank()) {
                    Text(
                        preview,
                        style = MaterialTheme.typography.bodyMedium.forUserText(),
                        color = colors.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FlowRow(
                    modifier = Modifier.padding(top = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    if (note.isPinned) {
                        Icon(Icons.Rounded.PushPin, contentDescription = Translations.get("pinned", isFarsi), tint = colors.primary, modifier = Modifier.size(16.dp))
                    }
                    if (note.isFavorite) {
                        Icon(Icons.Rounded.Favorite, contentDescription = Translations.get("favorite", isFarsi), tint = colors.primary, modifier = Modifier.size(16.dp))
                    }
                    Text(date, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                    Tags.parse(note.tags).take(4).forEach { tag -> TagChip(tag, onClick = { onTagClick(tag) }) }
                }
            }
            IconButton(onClick = onMenuClick, modifier = Modifier.testTag("note_menu_${note.id}")) {
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = Translations.get("more_options", isFarsi),
                    tint = colors.onSurfaceVariant
                )
            }
        }
    }
}
