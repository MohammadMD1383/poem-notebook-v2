package ir.mmd.androidDev.poemNotebook.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.mmd.androidDev.poemNotebook.data.database.FolderEntity
import ir.mmd.androidDev.poemNotebook.ui.translation.Translations
import ir.mmd.androidDev.poemNotebook.ui.viewmodel.PoetryViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: PoetryViewModel,
    modifier: Modifier = Modifier
) {
    val isFarsi = viewModel.isFarsi
    var query by remember { mutableStateOf(viewModel.searchQuery) }

    // Dialog state for folder select
    var showFolderSelectorDialog by remember { mutableStateOf(false) }
    // Menu state for block type limit and tag limit
    var showTypeMenu by remember { mutableStateOf(false) }
    var showTagMenu by remember { mutableStateOf(false) }

    val allFolders by viewModel.allFoldersFlow.collectAsState()
    val allTags by viewModel.allTagsFlow.collectAsState()

    // Trigger search on query changes or filter changes
    LaunchedEffect(
        query,
        viewModel.searchTagFilter,
        viewModel.searchFolderFilter,
        viewModel.searchTypeFilter,
        viewModel.isRegexSearch,
        viewModel.searchInTitle,
        viewModel.searchInContent,
        viewModel.searchInCaptions,
        viewModel.searchInTags
    ) {
        viewModel.searchQuery = query
        viewModel.performSearch()
    }

    Scaffold(
        modifier = modifier.testTag("search_screen"),
        topBar = {
            TopAppBar(
                title = {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(Translations.get("search_hint", isFarsi), fontSize = 14.sp) },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            IconButton(
                                onClick = { viewModel.isRegexSearch = !viewModel.isRegexSearch },
                                modifier = Modifier.testTag("regex_toggle_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Terminal,
                                    contentDescription = "Toggle Regex Search",
                                    tint = if (viewModel.isRegexSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .testTag("search_query_input"),
                        textStyle = LocalTextStyle.current.copy(textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left)
                    )
                },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateToScreen("explorer") }) {
                        Icon(
                            imageVector = if (isFarsi) Icons.AutoMirrored.Rounded.KeyboardArrowRight else Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Search Target Options Selection Pane
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Search scopes row (Choose where to scan query)
                Text(
                    text = if (isFarsi) "بخش‌های مورد جستجو:" else "Search fields:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold,
                    textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isFarsi) Arrangement.End else Arrangement.Start,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val scopeChips = listOf(
                        Triple(if (isFarsi) "عناوین یادداشت" else "Titles", viewModel.searchInTitle) {
                            val activeCount = (if (viewModel.searchInTitle) 1 else 0) + (if (viewModel.searchInContent) 1 else 0) + (if (viewModel.searchInCaptions) 1 else 0) + (if (viewModel.searchInTags) 1 else 0)
                            if (!viewModel.searchInTitle || activeCount > 1) {
                                viewModel.searchInTitle = !viewModel.searchInTitle
                            }
                        },
                        Triple(if (isFarsi) "محتوای متنی" else "Content Blocks", viewModel.searchInContent) {
                            val activeCount = (if (viewModel.searchInTitle) 1 else 0) + (if (viewModel.searchInContent) 1 else 0) + (if (viewModel.searchInCaptions) 1 else 0) + (if (viewModel.searchInTags) 1 else 0)
                            if (!viewModel.searchInContent || activeCount > 1) {
                                viewModel.searchInContent = !viewModel.searchInContent
                            }
                        },
                        Triple(if (isFarsi) "توضیحات تصاویر" else "Image Captions", viewModel.searchInCaptions) {
                            val activeCount = (if (viewModel.searchInTitle) 1 else 0) + (if (viewModel.searchInContent) 1 else 0) + (if (viewModel.searchInCaptions) 1 else 0) + (if (viewModel.searchInTags) 1 else 0)
                            if (!viewModel.searchInCaptions || activeCount > 1) {
                                viewModel.searchInCaptions = !viewModel.searchInCaptions
                            }
                        },
                        Triple(if (isFarsi) "برچسب‌ها" else "Tags", viewModel.searchInTags) {
                            val activeCount = (if (viewModel.searchInTitle) 1 else 0) + (if (viewModel.searchInContent) 1 else 0) + (if (viewModel.searchInCaptions) 1 else 0) + (if (viewModel.searchInTags) 1 else 0)
                            if (!viewModel.searchInTags || activeCount > 1) {
                                viewModel.searchInTags = !viewModel.searchInTags
                            }
                        }
                    )

                    scopeChips.forEach { (label, isSelected, toggleFn) ->
                        FilterChip(
                            selected = isSelected,
                            onClick = toggleFn,
                            label = { Text(label, fontSize = 11.sp) },
                            modifier = Modifier.padding(horizontal = 2.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                // Advanced limitations Row (Folder select, block types, tags)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isFarsi) Arrangement.End else Arrangement.Start,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // 1. Deep Folder filter (Click opens AlertDialog browser selector)
                    FilterChip(
                        selected = viewModel.searchFolderFilter != null,
                        onClick = { showFolderSelectorDialog = true },
                        label = {
                            val currentFolderObj = allFolders.find { it.id == viewModel.searchFolderFilter }
                            val folderLabel = currentFolderObj?.name ?: Translations.get("root_folder", isFarsi)
                            Text("${Translations.get("filter_by_folder", isFarsi)} : $folderLabel", fontSize = 11.sp)
                        },
                        leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(14.dp)) },
                        modifier = Modifier.padding(horizontal = 2.dp)
                    )

                    // 2. Tag limits filter (Dropdown containing distinct tag list)
                    Box {
                        FilterChip(
                            selected = viewModel.searchTagFilter.isNotBlank(),
                            onClick = { showTagMenu = true },
                            label = {
                                val tagLabel = if (viewModel.searchTagFilter.isBlank()) {
                                    if (isFarsi) "همه" else "ALL"
                                } else "#${viewModel.searchTagFilter}"
                                Text("${Translations.get("filter_by_tag", isFarsi)} : $tagLabel", fontSize = 11.sp)
                            },
                            leadingIcon = { Icon(Icons.Rounded.LocalOffer, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            modifier = Modifier.padding(horizontal = 2.dp)
                        )

                        DropdownMenu(expanded = showTagMenu, onDismissRequest = { showTagMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(if (isFarsi) "لغو فیلتر برچسب" else "Clear Tag Filter") },
                                onClick = {
                                    viewModel.searchTagFilter = ""
                                    showTagMenu = false
                                }
                            )
                            allTags.forEach { tag ->
                                DropdownMenuItem(
                                    text = { Text("#$tag") },
                                    onClick = {
                                        viewModel.searchTagFilter = tag
                                        showTagMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // 3. Content Block Type bounds filter
                    Box {
                        FilterChip(
                            selected = viewModel.searchTypeFilter.isNotBlank() && viewModel.searchTypeFilter != "ALL",
                            onClick = { showTypeMenu = true },
                            label = {
                                val typeLabel = viewModel.searchTypeFilter.ifBlank { "ALL" }
                                Text("${Translations.get("filter_by_type", isFarsi)} : $typeLabel", fontSize = 11.sp)
                            },
                            leadingIcon = { Icon(Icons.Rounded.FilterList, contentDescription = null, modifier = Modifier.size(14.dp)) },
                            modifier = Modifier.padding(horizontal = 2.dp)
                        )

                        DropdownMenu(expanded = showTypeMenu, onDismissRequest = { showTypeMenu = false }) {
                            listOf("ALL", "TEXT", "CODE", "TABLE", "IMAGE").forEach { t ->
                                DropdownMenuItem(
                                    text = { Text(t) },
                                    onClick = {
                                        viewModel.searchTypeFilter = if (t == "ALL") "" else t
                                        showTypeMenu = false
                                    }
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f))

            // Results Headline Section
            Text(
                text = "${Translations.get("search_results", isFarsi)} : ${viewModel.searchResults.size}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left
            )

            if (viewModel.searchResults.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(imageVector = Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f), modifier = Modifier.size(48.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(Translations.get("no_results", isFarsi), color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f))
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(viewModel.searchResults) { item ->
                        var isVisible by remember { mutableStateOf(false) }
                        LaunchedEffect(Unit) {
                            isVisible = true
                        }
                        val alpha by animateFloatAsState(
                            targetValue = if (isVisible) 1f else 0f,
                            animationSpec = androidx.compose.animation.core.tween(durationMillis = 200),
                            label = "fade"
                        )
                        val scale by animateFloatAsState(
                            targetValue = if (isVisible) 1f else 0.96f,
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
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { viewModel.openNoteForEditing(item.note.id) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp),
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
                                    HighlightedText(
                                        text = item.note.title,
                                        query = query,
                                        isRegex = viewModel.isRegexSearch,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier.weight(1f),
                                        textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left
                                    )
                                    if (item.parentFolderName.isNotBlank()) {
                                        AssistChip(
                                            onClick = {},
                                            label = { Text(item.parentFolderName, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                            leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(12.dp)) },
                                            modifier = Modifier.height(24.dp)
                                        )
                                    }
                                }
                                
                                Spacer(modifier = Modifier.height(8.dp))
                                
                                HighlightedText(
                                    text = item.snippet,
                                    query = query,
                                    isRegex = viewModel.isRegexSearch,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                    ),
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                // If note contains tag labels, print them gracefully on card footer
                                if (item.note.tags.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    FlowRow(
                                        horizontalArrangement = if (isFarsi) Arrangement.End else Arrangement.Start,
                                        verticalArrangement = Arrangement.Center,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        item.note.tags.split(",")
                                            .map { it.trim() }
                                            .filter { it.isNotEmpty() }
                                            .forEach { tag ->
                                                SuggestionChip(
                                                    onClick = {},
                                                    label = { Text("#$tag", fontSize = 10.sp) },
                                                    modifier = Modifier
                                                        .height(22.dp)
                                                        .padding(horizontal = 2.dp)
                                                )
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

    // Interactive Deep Folder Navigator Selection Dialog
    if (showFolderSelectorDialog) {
        var dialogCurrentFolderId by remember { mutableStateOf(viewModel.searchFolderFilter) }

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

        AlertDialog(
            onDismissRequest = { showFolderSelectorDialog = false },
            title = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isFarsi) Alignment.End else Alignment.Start
                ) {
                    Text(
                        text = if (isFarsi) "انتخاب پوشه برای جستجو" else "Select Search Folder",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (isFarsi) "محدود کردن جستجو به این پوشه و زیرشاخه‌های آن" else "Filter search to notes inside this directory",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Path Navigator Bar (Breadcrumbs style)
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
                                    imageVector = Icons.Rounded.ArrowUpward,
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
                        }
                    }

                    // Directory subfolders explorer list
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        if (currentSubfolders.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderOpen,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                    modifier = Modifier.size(40.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = Translations.get("no_subfolders", isFarsi),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize().padding(4.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                items(currentSubfolders) { folder ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable {
                                                dialogCurrentFolderId = folder.id
                                            }
                                            .padding(horizontal = 8.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Folder,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )

                                        Spacer(modifier = Modifier.width(8.dp))

                                        Text(
                                            text = folder.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )

                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = "Open",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                            modifier = Modifier.size(16.dp)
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
                    // Filter selection click
                    Button(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.searchFolderFilter = dialogCurrentFolderId
                            showFolderSelectorDialog = false
                        }
                    ) {
                        Text(
                            text = if (isFarsi) "انتخاب پوشه" else "Select Folder",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Reset / Search in all folders
                    FilledTonalButton(
                        modifier = Modifier.weight(1f),
                        onClick = {
                            viewModel.searchFolderFilter = null
                            showFolderSelectorDialog = false
                        }
                    ) {
                        Text(
                            text = if (isFarsi) "کل پوشه‌ها" else "All Folders",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showFolderSelectorDialog = false }
                ) {
                    Text(Translations.get("cancel", isFarsi))
                }
            }
        )
    }
}

// Custom Highlighting Text Engine Component
@Composable
fun HighlightedText(
    text: String,
    query: String,
    isRegex: Boolean,
    modifier: Modifier = Modifier,
    style: TextStyle = TextStyle.Default,
    highlightColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    highlightTextColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textAlign: TextAlign? = null
) {
    val annotatedString = remember(text, query, isRegex) {
        buildAnnotatedString {
            if (query.isBlank()) {
                append(text)
            } else {
                try {
                    val regex = if (isRegex) {
                        query.toRegex(RegexOption.IGNORE_CASE)
                    } else {
                        Regex.escape(query).toRegex(RegexOption.IGNORE_CASE)
                    }
                    val matches = regex.findAll(text)
                    var lastIndex = 0
                    for (match in matches) {
                        val range = match.range
                        if (range.first > lastIndex) {
                            append(text.substring(lastIndex, range.first))
                        }
                        withStyle(SpanStyle(
                            background = highlightColor,
                            color = highlightTextColor,
                            fontWeight = FontWeight.Bold
                        )) {
                            append(text.substring(range.first, range.last + 1))
                        }
                        lastIndex = range.last + 1
                    }
                    if (lastIndex < text.length) {
                        append(text.substring(lastIndex))
                    }
                } catch (_: Exception) {
                    // Fallback to normal text in case of invalid regex or error
                    append(text)
                }
            }
        }
    }

    Text(
        text = annotatedString,
        modifier = modifier,
        style = style,
        maxLines = maxLines,
        overflow = overflow,
        textAlign = textAlign
    )
}
