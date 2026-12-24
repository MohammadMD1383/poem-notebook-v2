package ir.mmd.androidDev.poemNotebook.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.mmd.androidDev.poemNotebook.data.search.SearchEngine
import ir.mmd.androidDev.poemNotebook.ui.translation.Translations
import ir.mmd.androidDev.poemNotebook.ui.viewmodel.PoetryViewModel

/** Browse the folders and choose one. Used to move, to copy, and to narrow down a search. */
@Composable
fun FolderPickerSheet(
    viewModel: PoetryViewModel,
    title: String,
    confirm: String,
    initialFolderId: Long?,
    onPick: (Long?) -> Unit,
    onDismiss: () -> Unit,
    hiddenFolderId: Long? = null, // a folder cannot be moved into itself
    allowCreate: Boolean = true
) {
    val isFarsi = viewModel.isFarsi
    val allFolders by viewModel.allFoldersFlow.collectAsState()
    var currentId by remember { mutableStateOf(initialFolderId) }
    var showCreate by remember { mutableStateOf(false) }

    val hidden = remember(hiddenFolderId, allFolders) {
        hiddenFolderId?.let { SearchEngine.withDescendants(it, allFolders) }.orEmpty()
    }
    val current = allFolders.firstOrNull { it.id == currentId }
    val children = allFolders.filter { it.parentId == currentId && it.id !in hidden }

    AppSheet(onDismiss = onDismiss, title = title) { close ->
        Surface(
            shape = segmentShape(isFirst = true, isLast = false),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .clickable(enabled = current != null) { currentId = current?.parentId }
                    .heightIn(min = 56.dp)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(if (current == null) Icons.Rounded.Home else Icons.Rounded.KeyboardArrowUp, contentDescription = Translations.get("go_up", isFarsi).takeIf { current != null })
                Text(
                    current?.name ?: Translations.get("root_folder", isFarsi),
                    style = MaterialTheme.typography.titleMedium.forUserText(),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Column(Modifier.padding(top = 2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (children.isEmpty()) {
                Surface(shape = segmentShape(false, true), color = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        Translations.get("no_subfolders", isFarsi),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
            children.forEachIndexed { i, folder ->
                Surface(
                    onClick = { currentId = folder.id },
                    shape = segmentShape(false, i == children.lastIndex),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pick_folder_${folder.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = 56.dp)
                            .padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            folder.name,
                            style = MaterialTheme.typography.bodyLarge.forUserText(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (allowCreate) {
                TextButton(onClick = { showCreate = true }) {
                    Icon(Icons.Rounded.CreateNewFolder, contentDescription = null, modifier = Modifier.padding(end = 8.dp))
                    Text(Translations.get("new_folder", isFarsi))
                }
            } else {
                TextButton(onClick = { close { } }) { Text(Translations.get("cancel", isFarsi)) }
            }
            Button(onClick = { close { onPick(currentId) } }, modifier = Modifier.testTag("pick_folder_confirm")) { Text(confirm) }
        }
    }

    if (showCreate) {
        TextInputDialog(
            title = Translations.get("new_folder", isFarsi),
            label = Translations.get("folder_name", isFarsi),
            confirm = Translations.get("create", isFarsi),
            isFarsi = isFarsi,
            tag = "picker_folder",
            onConfirm = { viewModel.createFolder(it, currentId) },
            onDismiss = { showCreate = false }
        )
    }
}
