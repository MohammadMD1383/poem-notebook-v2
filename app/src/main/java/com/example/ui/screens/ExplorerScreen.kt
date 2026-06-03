package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.FolderEntity
import com.example.data.database.NoteEntity
import com.example.ui.translation.Translations
import com.example.ui.viewmodel.PoetryViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ExplorerScreen(
    viewModel: PoetryViewModel,
    modifier: Modifier = Modifier
) {
    val isFarsi = viewModel.isFarsi

    var isFabMenuExpanded by remember { mutableStateOf(false) }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showCreateNoteDialog by remember { mutableStateOf(false) }
    var folderNameToCreate by remember { mutableStateOf("") }
    var noteTitleToCreate by remember { mutableStateOf("") }

    // Folder Actions Dialog
    var selectedFolderForActions by remember { mutableStateOf<FolderEntity?>(null) }
    var showFolderActionsMenu by remember { mutableStateOf(false) }
    var showRenameFolderDialog by remember { mutableStateOf(false) }
    var folderRenameName by remember { mutableStateOf("") }
    var showDeleteFolderConfirmDialog by remember { mutableStateOf(false) }

    // Note Actions Dialog
    var selectedNoteForActions by remember { mutableStateOf<NoteEntity?>(null) }
    var showNoteActionsMenu by remember { mutableStateOf(false) }
    var showRenameNoteDialog by remember { mutableStateOf(false) }
    var noteRenameTitle by remember { mutableStateOf("") }
    var showMoveNoteDialog by remember { mutableStateOf(false) }

    val context = LocalContext.current

    Scaffold(
        modifier = modifier.testTag("explorer_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = Translations.get("app_name", isFarsi),
                        fontWeight = FontWeight.Bold,
                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                    )
                },
                actions = {
                    IconButton(
                        onClick = { viewModel.navigateToScreen("search") },
                        modifier = Modifier.testTag("search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search"
                        )
                    }
                    IconButton(
                        onClick = { viewModel.navigateToScreen("settings") },
                        modifier = Modifier.testTag("settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.primary
                )
            )
        },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Stack of options (visible when isFabMenuExpanded is true)
                AnimatedVisibility(
                    visible = isFabMenuExpanded,
                    enter = fadeIn(animationSpec = spring()) + slideInVertically(initialOffsetY = { it / 2 }, animationSpec = spring()),
                    exit = fadeOut(animationSpec = spring()) + slideOutVertically(targetOffsetY = { it / 2 }, animationSpec = spring())
                ) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // 1. Document (represents "New Note")
                        Card(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable {
                                    isFabMenuExpanded = false
                                    noteTitleToCreate = ""
                                    showCreateNoteDialog = true
                                }
                                .testTag("new_note_fab"),
                            shape = CircleShape,
                            colors = CardDefaults.cardColors(
                                containerColor = Color(0xFFE5E7FA)
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .padding(horizontal = 24.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Email,
                                    contentDescription = "Document",
                                    tint = Color(0xFF3C3E52),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = if (isFarsi) "سند" else "Document",
                                    color = Color(0xFF3C3E52),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                            }
                        }

                        // 2. Folder (represents "New Folder")
                        Card(
                            modifier = Modifier
                                .height(48.dp)
                                .clickable {
                                    isFabMenuExpanded = false
                                    folderNameToCreate = ""
                                    showCreateFolderDialog = true
                                }
                                .testTag("new_folder_fab"),
                            shape = CircleShape,
                            colors = CardDefaults.cardColors(
                                containerColor = Color(0xFFE5E7FA)
                            ),
                            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .padding(horizontal = 24.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Folder,
                                    contentDescription = "Folder",
                                    tint = Color(0xFF3C3E52),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = if (isFarsi) "پوشه" else "Folder",
                                    color = Color(0xFF3C3E52),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }
                }

                val fabRotation by androidx.compose.animation.core.animateFloatAsState(
                    targetValue = if (isFabMenuExpanded) 135f else 0f,
                    animationSpec = androidx.compose.animation.core.spring(
                        stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
                    ),
                    label = "fab_rotation"
                )

                // Main Circular Trigger button
                FloatingActionButton(
                    onClick = { isFabMenuExpanded = !isFabMenuExpanded },
                    shape = CircleShape,
                    containerColor = Color(0xFF50516A),
                    contentColor = Color.White,
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 8.dp),
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("fab_menu_trigger")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Menu Toggle",
                        modifier = Modifier
                            .size(24.dp)
                            .graphicsLayer {
                                rotationZ = fabRotation
                            }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Breadcrumbs Bar
            Breadcrumbs(
                viewModel = viewModel,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            )

            HorizontalDivider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f))

            // Directories / Files Lazy list
            if (viewModel.currentFolders.isEmpty() && viewModel.currentNotes.isEmpty()) {
                // Empty state placeholder
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.FlutterDash, // beautiful artistic bird/poem icon fallback
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                            modifier = Modifier.size(72.dp)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = Translations.get("empty_folder_placeholder", isFarsi),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = {
                                noteTitleToCreate = ""
                                showCreateNoteDialog = true
                            }
                        ) {
                            Text(Translations.get("new_note", isFarsi))
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 80.dp, top = 8.dp)
                ) {
                    // Show Folders first
                    if (viewModel.currentFolders.isNotEmpty()) {
                        items(viewModel.currentFolders, key = { "folder_${it.id}" }) { folder ->
                            FolderCard(
                                folder = folder,
                                isFarsi = isFarsi,
                                onClick = { viewModel.navigateIntoFolder(folder) },
                                onLongClick = {
                                    selectedFolderForActions = folder
                                    folderRenameName = folder.name
                                    showFolderActionsMenu = true
                                }
                            )
                        }
                    }

                    // Divider segment if both exist
                    if (viewModel.currentFolders.isNotEmpty() && viewModel.currentNotes.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }

                    // Show Notes
                    if (viewModel.currentNotes.isNotEmpty()) {
                        items(viewModel.currentNotes, key = { "note_${it.id}" }) { note ->
                            NoteCard(
                                note = note,
                                isFarsi = isFarsi,
                                onClick = { viewModel.openNoteForEditing(note.id) },
                                onLongClick = {
                                    selectedNoteForActions = note
                                    noteRenameTitle = note.title
                                    showNoteActionsMenu = true
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    // --- POPUPS & DIALOGS ---

    // 1. Create Folder Dialog
    if (showCreateFolderDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = { Text(Translations.get("new_folder", isFarsi)) },
            text = {
                OutlinedTextField(
                    value = folderNameToCreate,
                    onValueChange = { folderNameToCreate = it },
                    label = { Text(Translations.get("folder_name", isFarsi)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("folder_name_input"),
                    textStyle = LocalTextStyle.current.copy(textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (folderNameToCreate.isNotBlank()) {
                            viewModel.createFolder(folderNameToCreate)
                            showCreateFolderDialog = false
                        }
                    },
                    modifier = Modifier.testTag("folder_create_confirm")
                ) {
                    Text(Translations.get("create", isFarsi))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) {
                    Text(Translations.get("cancel", isFarsi))
                }
            }
        )
    }

    // 2. Create Note Dialog
    if (showCreateNoteDialog) {
        AlertDialog(
            onDismissRequest = { showCreateNoteDialog = false },
            title = { Text(Translations.get("new_note", isFarsi)) },
            text = {
                OutlinedTextField(
                    value = noteTitleToCreate,
                    onValueChange = { noteTitleToCreate = it },
                    label = { Text(Translations.get("note_title", isFarsi)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_title_input"),
                    textStyle = LocalTextStyle.current.copy(textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left)
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (noteTitleToCreate.isNotBlank()) {
                            viewModel.createNote(noteTitleToCreate)
                            showCreateNoteDialog = false
                        }
                    },
                    modifier = Modifier.testTag("note_create_confirm")
                ) {
                    Text(Translations.get("create", isFarsi))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateNoteDialog = false }) {
                    Text(Translations.get("cancel", isFarsi))
                }
            }
        )
    }

    // 3. Folder Actions Bottom Menu or Dialog
    if (showFolderActionsMenu && selectedFolderForActions != null) {
        val folder = selectedFolderForActions!!
        AlertDialog(
            onDismissRequest = { showFolderActionsMenu = false },
            title = { Text(folder.name, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            showFolderActionsMenu = false
                            showRenameFolderDialog = true
                        }
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(Translations.get("rename", isFarsi))
                    }
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        onClick = {
                            showFolderActionsMenu = false
                            showDeleteFolderConfirmDialog = true
                        }
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(Translations.get("delete", isFarsi))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showFolderActionsMenu = false }) {
                    Text(Translations.get("cancel", isFarsi))
                }
            }
        )
    }

    // 4. Rename Folder Dialog
    if (showRenameFolderDialog && selectedFolderForActions != null) {
        AlertDialog(
            onDismissRequest = { showRenameFolderDialog = false },
            title = { Text(Translations.get("rename", isFarsi)) },
            text = {
                OutlinedTextField(
                    value = folderRenameName,
                    onValueChange = { folderRenameName = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (folderRenameName.isNotBlank()) {
                            viewModel.renameFolder(selectedFolderForActions!!.id, folderRenameName)
                            showRenameFolderDialog = false
                        }
                    }
                ) {
                    Text(Translations.get("save", isFarsi))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameFolderDialog = false }) {
                    Text(Translations.get("cancel", isFarsi))
                }
            }
        )
    }

    // 5. Delete Folder Cascade vs Move Up Dialog (R-07 Required!)
    if (showDeleteFolderConfirmDialog && selectedFolderForActions != null) {
        AlertDialog(
            onDismissRequest = { showDeleteFolderConfirmDialog = false },
            title = { Text(Translations.get("delete_folder_title", isFarsi), color = MaterialTheme.colorScheme.error) },
            text = {
                Text(Translations.get("delete_folder_prompt", isFarsi))
            },
            confirmButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        onClick = {
                            viewModel.deleteFolderCascade(selectedFolderForActions!!.id)
                            showDeleteFolderConfirmDialog = false
                            selectedFolderForActions = null
                        }
                    ) {
                        Text(Translations.get("delete_folder_cascade", isFarsi))
                    }
                    FilledTonalButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            viewModel.deleteFolderMoveContentsUp(selectedFolderForActions!!.id)
                            showDeleteFolderConfirmDialog = false
                            selectedFolderForActions = null
                        }
                    ) {
                        Text(Translations.get("delete_folder_move_up", isFarsi))
                    }
                    TextButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { showDeleteFolderConfirmDialog = false }
                    ) {
                        Text(Translations.get("cancel", isFarsi))
                    }
                }
            },
            dismissButton = {}
        )
    }

    // 6. Note Actions Dialog
    if (showNoteActionsMenu && selectedNoteForActions != null) {
        val note = selectedNoteForActions!!
        AlertDialog(
            onDismissRequest = { showNoteActionsMenu = false },
            title = { Text(note.title, fontWeight = FontWeight.Bold, maxLines = 1) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            showNoteActionsMenu = false
                            viewModel.openNoteForEditing(note.id)
                        }
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(Translations.get("edit_note", isFarsi))
                    }
                    FilledTonalButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            showNoteActionsMenu = false
                            showRenameNoteDialog = true
                        }
                    ) {
                        Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(Translations.get("rename", isFarsi))
                    }
                    FilledTonalButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            viewModel.duplicateNote(note.id)
                            showNoteActionsMenu = false
                        }
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(Translations.get("duplicate", isFarsi))
                    }
                    FilledTonalButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            showNoteActionsMenu = false
                            showMoveNoteDialog = true
                        }
                    ) {
                        Icon(Icons.Default.DriveFileMove, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(Translations.get("move", isFarsi))
                    }
                    Button(
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                        onClick = {
                            viewModel.deleteNoteCascade(note.id)
                            showNoteActionsMenu = false
                        }
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(Translations.get("delete", isFarsi))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showNoteActionsMenu = false }) {
                    Text(Translations.get("cancel", isFarsi))
                }
            }
        )
    }

    // 7. Rename Note Dialog
    if (showRenameNoteDialog && selectedNoteForActions != null) {
        AlertDialog(
            onDismissRequest = { showRenameNoteDialog = false },
            title = { Text(Translations.get("rename", isFarsi)) },
            text = {
                OutlinedTextField(
                    value = noteRenameTitle,
                    onValueChange = { noteRenameTitle = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (noteRenameTitle.isNotBlank()) {
                            viewModel.renameNoteActive(noteRenameTitle) // Updates active or target title
                            viewModel.loadCurrentFolderContents() // refreshes list of notes
                            showRenameNoteDialog = false
                        }
                    }
                ) {
                    Text(Translations.get("save", isFarsi))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameNoteDialog = false }) {
                    Text(Translations.get("cancel", isFarsi))
                }
            }
        )
    }

    // 8. Move Note Selector Layout Dialog with interactive subfolder navigation browser
    if (showMoveNoteDialog && selectedNoteForActions != null) {
        val note = selectedNoteForActions!!
        // Starts at the note's current folder
        var dialogCurrentFolderId by remember { mutableStateOf<Long?>(note.folderId) }
        val allFolders by viewModel.allFoldersFlow.collectAsState()

        // Path of folders leading from root down to dialogCurrentFolderId
        val parentPath = remember(dialogCurrentFolderId, allFolders) {
            val path = mutableListOf<FolderEntity>()
            var currId = dialogCurrentFolderId
            while (currId != null) {
                val folder = allFolders.find { it.id == currId }
                if (folder != null) {
                    path.add(0, folder)
                    currId = folder.parentId
                } else {
                    break
                }
            }
            path
        }

        // Subfolders of this parent directory only
        val currentSubfolders = remember(dialogCurrentFolderId, allFolders) {
            allFolders.filter { it.parentId == dialogCurrentFolderId }
        }

        var showInlineCreateField by remember { mutableStateOf(false) }
        var inlineNewFolderName by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showMoveNoteDialog = false },
            title = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isFarsi) Alignment.End else Alignment.Start
                ) {
                    Text(
                        text = Translations.get("file_browser_title", isFarsi),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isFarsi) "یادداشت فعلی: ${note.title}" else "Current Note: ${note.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Path Navigator Bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                            .padding(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // "Go Up" Button block
                            IconButton(
                                onClick = {
                                    dialogCurrentFolderId = if (parentPath.size >= 2) {
                                        parentPath[parentPath.size - 2].id
                                    } else {
                                        null
                                    }
                                },
                                enabled = dialogCurrentFolderId != null,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ArrowUpward,
                                    contentDescription = Translations.get("go_up", isFarsi),
                                    tint = if (dialogCurrentFolderId != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(4.dp))

                            // Breadcrumbs Trail
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .horizontalScroll(rememberScrollState()),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Start
                            ) {
                                // Root button
                                TextButton(
                                    onClick = { dialogCurrentFolderId = null },
                                    contentPadding = PaddingValues(horizontal = 4.dp),
                                    modifier = Modifier.height(28.dp)
                                ) {
                                    Text(
                                        text = Translations.get("root_folder", isFarsi),
                                        fontWeight = if (dialogCurrentFolderId == null) FontWeight.ExtraBold else FontWeight.Normal,
                                        fontSize = 11.sp,
                                        color = if (dialogCurrentFolderId == null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                parentPath.forEach { folderObj ->
                                    Text(
                                        text = "/",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                        modifier = Modifier.padding(horizontal = 2.dp)
                                    )
                                    TextButton(
                                        onClick = { dialogCurrentFolderId = folderObj.id },
                                        contentPadding = PaddingValues(horizontal = 4.dp),
                                        modifier = Modifier.height(28.dp)
                                    ) {
                                        Text(
                                            text = folderObj.name,
                                            fontWeight = if (dialogCurrentFolderId == folderObj.id) FontWeight.ExtraBold else FontWeight.Normal,
                                            fontSize = 11.sp,
                                            color = if (dialogCurrentFolderId == folderObj.id) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            VerticalDivider(modifier = Modifier.height(24.dp).padding(horizontal = 4.dp), color = MaterialTheme.colorScheme.outlineVariant)

                            // Add New Folder Inline Toggle
                            IconButton(
                                onClick = {
                                    showInlineCreateField = !showInlineCreateField
                                    inlineNewFolderName = ""
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(
                                    imageVector = if (showInlineCreateField) Icons.Default.Close else Icons.Default.CreateNewFolder,
                                    contentDescription = "New folder",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    // Inline Folder Creator Panel
                    if (showInlineCreateField) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth().animateContentSize()
                        ) {
                            Row(
                                modifier = Modifier.padding(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                OutlinedTextField(
                                    value = inlineNewFolderName,
                                    onValueChange = { inlineNewFolderName = it },
                                    placeholder = { Text(Translations.get("folder_name", isFarsi), fontSize = 11.sp) },
                                    modifier = Modifier.weight(1f).height(46.dp),
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontSize = 12.sp),
                                    singleLine = true,
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                                    )
                                )
                                Button(
                                    onClick = {
                                        if (inlineNewFolderName.isNotBlank()) {
                                            viewModel.createFolder(inlineNewFolderName.trim(), dialogCurrentFolderId)
                                            inlineNewFolderName = ""
                                            showInlineCreateField = false
                                        }
                                    },
                                    modifier = Modifier.height(36.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp)
                                ) {
                                    Text(Translations.get("create", isFarsi), fontSize = 11.sp)
                                }
                            }
                        }
                    }

                    // Main Explorer List Section
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(250.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        if (currentSubfolders.isEmpty()) {
                            // Empty directory state
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = Translations.get("no_subfolders", isFarsi),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (isFarsi) "با دکمه + بالا می‌توانید پوشه جدیدی همینجا بسازید" else "Use the + button to create a new folder here",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize().padding(4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                items(currentSubfolders) { folder ->
                                    val isItsOriginalFolder = (folder.id == note.folderId)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(
                                                if (isItsOriginalFolder) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                                else Color.Transparent
                                            )
                                            .clickable {
                                                // Drills down inside this directory
                                                dialogCurrentFolderId = folder.id
                                            }
                                            .padding(horizontal = 8.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Folder,
                                            contentDescription = null,
                                            tint = if (isItsOriginalFolder) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(24.dp)
                                        )

                                        Spacer(modifier = Modifier.width(10.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = folder.name,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Medium,
                                                color = if (isItsOriginalFolder) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (isItsOriginalFolder) {
                                                Text(
                                                    text = if (isFarsi) "(پوشه فعلی یادداشت)" else "(Current Note Folder)",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.secondary,
                                                    fontSize = 10.sp
                                                )
                                            }
                                        }

                                        Icon(
                                            imageVector = Icons.Default.ChevronRight,
                                            contentDescription = "Open",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f),
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isNoteAlreadyInThisFolder = (dialogCurrentFolderId == note.folderId)

                    // Move Here
                    Button(
                        modifier = Modifier.weight(1f),
                        enabled = !isNoteAlreadyInThisFolder,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        onClick = {
                            viewModel.moveNote(note.id, dialogCurrentFolderId)
                            showMoveNoteDialog = false
                        }
                    ) {
                        Text(Translations.get("move_here", isFarsi), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    // Copy Here
                    FilledTonalButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.duplicateNoteToFolder(note.id, dialogCurrentFolderId)
                            showMoveNoteDialog = false
                        }
                    ) {
                        Text(Translations.get("copy_here", isFarsi), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showMoveNoteDialog = false }
                ) {
                    Text(Translations.get("cancel", isFarsi))
                }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Breadcrumbs(
    viewModel: PoetryViewModel,
    modifier: Modifier = Modifier
) {
    val isFarsi = viewModel.isFarsi
    val stack = viewModel.folderStackByBreadcrumbs

    FlowRow(
        modifier = modifier.animateContentSize(),
        horizontalArrangement = Arrangement.Start,
        verticalArrangement = Arrangement.Center
    ) {
        // Home Button
        TextButton(
            onClick = { viewModel.navigateToBreadcrumbIndex(-1) },
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
        ) {
            Icon(Icons.Default.Home, contentDescription = "Home", modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = Translations.get("breadcrumb_home", isFarsi),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (viewModel.currentFolderId == null) FontWeight.Bold else FontWeight.Normal
            )
        }

        stack.forEachIndexed { index, folder ->
            Icon(
                imageVector = if (isFarsi) Icons.Default.KeyboardArrowLeft else Icons.Default.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                modifier = Modifier
                    .align(Alignment.CenterVertically)
                    .size(14.dp)
            )

            TextButton(
                onClick = { viewModel.navigateToBreadcrumbIndex(index) },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(
                    text = folder.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = if (index == stack.lastIndex) FontWeight.Bold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FolderCard(
    folder: FolderEntity,
    isFarsi: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isVisible = true
    }
    val alpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 300),
        label = "fade"
    )
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isVisible) 1f else 0.93f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessLow
        ),
        label = "scale"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha
                this.scaleX = scale
                this.scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("folder_item_${folder.id}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (isFarsi) Arrangement.End else Arrangement.Start
        ) {
            if (!isFarsi) {
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = if (isFarsi) Alignment.End else Alignment.Start
            ) {
                Text(
                    text = folder.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isFarsi) {
                Spacer(modifier = Modifier.width(16.dp))
                Icon(
                    imageVector = Icons.Default.Folder,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun NoteCard(
    note: NoteEntity,
    isFarsi: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    var isVisible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        isVisible = true
    }
    val alpha by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isVisible) 1f else 0f,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 300),
        label = "fade"
    )
    val scale by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (isVisible) 1f else 0.93f,
        animationSpec = androidx.compose.animation.core.spring(
            dampingRatio = androidx.compose.animation.core.Spring.DampingRatioMediumBouncy,
            stiffness = androidx.compose.animation.core.Spring.StiffnessLow
        ),
        label = "scale"
    )

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.alpha = alpha
                this.scaleX = scale
                this.scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .testTag("note_item_${note.id}"),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        shape = RoundedCornerShape(12.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = if (isFarsi) Alignment.End else Alignment.Start
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = if (isFarsi) Arrangement.End else Arrangement.Start
            ) {
                if (!isFarsi) {
                    Icon(
                        imageVector = Icons.Outlined.Book,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                }

                Text(
                    text = note.title,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left
                )

                if (isFarsi) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Icon(
                        imageVector = Icons.Outlined.Book,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Show updated timestamp
            val formatter = remember { SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault()) }
            val formattedDate = formatter.format(Date(note.updatedAt))

            Text(
                text = formattedDate,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left,
                modifier = Modifier.fillMaxWidth()
            )

            // Render tags badges
            if (note.tags.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isFarsi) Arrangement.End else Arrangement.Start,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    note.tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach { tag ->
                        SuggestionChip(
                            onClick = {},
                            label = { Text(tag, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .height(24.dp),
                            shape = RoundedCornerShape(16.dp)
                        )
                    }
                }
            }
        }
    }
}
