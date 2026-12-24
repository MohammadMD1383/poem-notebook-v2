package ir.mmd.androidDev.poemNotebook.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RestoreFromTrash
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.mmd.androidDev.poemNotebook.ui.components.*
import ir.mmd.androidDev.poemNotebook.ui.translation.Translations
import ir.mmd.androidDev.poemNotebook.ui.viewmodel.PoetryViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TrashScreen(viewModel: PoetryViewModel, modifier: Modifier = Modifier) {
    val isFarsi = viewModel.isFarsi
    fun tr(key: String) = Translations.get(key, isFarsi)
    val notes by viewModel.trash.collectAsState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    var confirmEmpty by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf<Long?>(null) }

    Scaffold(
        modifier = modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .testTag("trash_screen"),
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { AppSnackbarHost(viewModel) },
        topBar = {
            MediumFlexibleTopAppBar(
                title = { Text(tr("trash")) },
                subtitle = { Text(tr("trash_hint")) },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr("back"))
                    }
                },
                actions = {
                    if (notes.isNotEmpty()) TextButton(onClick = { confirmEmpty = true }) { Text(tr("empty_trash")) }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(
                    start = 16.dp, end = 16.dp,
                    top = padding.calculateTopPadding() + 8.dp,
                    bottom = padding.calculateBottomPadding() + 24.dp
                ),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (notes.isEmpty()) item(key = "empty") {
                    EmptyState(Icons.Rounded.DeleteOutline, tr("trash_empty_title"), tr("trash_empty_message"), Modifier.animateItem())
                }
                itemsIndexed(notes, key = { _, note -> note.id }) { index, note ->
                    Surface(
                        shape = segmentShape(index == 0, index == notes.lastIndex),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                    ) {
                        Row(Modifier.padding(start = 20.dp, end = 4.dp, top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    note.title.ifBlank { tr("untitled") },
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    tr("deleted_on") + " " + viewModel.formatNoteDate(note.deletedAt ?: note.updatedAt),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { viewModel.restoreNote(note.id) }, modifier = Modifier.testTag("restore_${note.id}")) {
                                Icon(Icons.Rounded.RestoreFromTrash, contentDescription = tr("restore"), tint = MaterialTheme.colorScheme.primary)
                            }
                            IconButton(onClick = { confirmDelete = note.id }) {
                                Icon(Icons.Rounded.DeleteForever, contentDescription = tr("delete_forever"), tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmEmpty) {
        ConfirmDialog(
            tr("empty_trash"), tr("empty_trash_message"), tr("delete_forever"), isFarsi,
            onConfirm = { viewModel.emptyTrash() }, onDismiss = { confirmEmpty = false }
        )
    }
    confirmDelete?.let { id ->
        ConfirmDialog(
            tr("delete_forever"), tr("delete_forever_message"), tr("delete_forever"), isFarsi,
            onConfirm = { viewModel.deleteNoteForever(id) }, onDismiss = { confirmDelete = null }
        )
    }
}
