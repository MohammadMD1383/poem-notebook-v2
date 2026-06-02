package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.translation.Translations
import com.example.ui.viewmodel.PoetryViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: PoetryViewModel,
    modifier: Modifier = Modifier
) {
    val isFarsi = viewModel.isFarsi
    var query by remember { mutableStateOf(viewModel.searchQuery) }

    // Dropdown expanded states
    var showFolderMenu by remember { mutableStateOf(false) }
    var showTypeMenu by remember { mutableStateOf(false) }

    val allFolders by viewModel.foldersFlow.collectAsState()

    // Trigger search on query changes or filter changes
    LaunchedEffect(
        query,
        viewModel.searchTagFilter,
        viewModel.searchFolderFilter,
        viewModel.searchTypeFilter,
        viewModel.isRegexSearch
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
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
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
                            imageVector = if (isFarsi) Icons.Default.KeyboardArrowRight else Icons.Default.KeyboardArrowLeft,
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
            // Filter Controls Row
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Regex search toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = Translations.get("regex_search", isFarsi),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Switch(
                        checked = viewModel.isRegexSearch,
                        onCheckedChange = { viewModel.isRegexSearch = it },
                        modifier = Modifier.testTag("regex_switch")
                    )
                }

                // Filter selectors: Folder limit and Block type limit
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.Center
                ) {
                    // Folder limits filter
                    Box {
                        FilterChip(
                            selected = viewModel.searchFolderFilter != null,
                            onClick = { showFolderMenu = true },
                            label = {
                                val currentFolderObj = allFolders.find { it.id == viewModel.searchFolderFilter }
                                val folderLabel = currentFolderObj?.name ?: Translations.get("root_folder", isFarsi)
                                Text("${Translations.get("filter_by_folder", isFarsi)} : $folderLabel")
                            },
                            leadingIcon = { Icon(Icons.Default.Folder, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )

                        DropdownMenu(expanded = showFolderMenu, onDismissRequest = { showFolderMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(Translations.get("root_folder", isFarsi)) },
                                onClick = {
                                    viewModel.searchFolderFilter = null
                                    showFolderMenu = false
                                }
                            )
                            allFolders.forEach { f ->
                                DropdownMenuItem(
                                    text = { Text(f.name) },
                                    onClick = {
                                        viewModel.searchFolderFilter = f.id
                                        showFolderMenu = false
                                    }
                                )
                            }
                        }
                    }

                    // Content Block Type limits filter
                    Box {
                        FilterChip(
                            selected = viewModel.searchTypeFilter.isNotBlank() && viewModel.searchTypeFilter != "ALL",
                            onClick = { showTypeMenu = true },
                            label = {
                                val typeLabel = if (viewModel.searchTypeFilter.isBlank()) "ALL" else viewModel.searchTypeFilter
                                Text("${Translations.get("filter_by_type", isFarsi)} : $typeLabel")
                            },
                            leadingIcon = { Icon(Icons.Default.FilterList, contentDescription = null, modifier = Modifier.size(16.dp)) }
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

            // Results List
            Text(
                text = "${Translations.get("search_results", isFarsi)} : ${viewModel.searchResults.size}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left
            )

            if (viewModel.searchResults.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(imageVector = Icons.Default.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f), modifier = Modifier.size(48.dp))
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
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(viewModel.searchResults) { item ->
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
                                .clickable { viewModel.openNoteForEditing(item.note.id) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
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
                                    Text(
                                        text = item.note.title,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f),
                                        textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left
                                    )
                                    if (item.parentFolderName.isNotBlank()) {
                                        Text(
                                            text = item.parentFolderName,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f),
                                            modifier = Modifier.padding(horizontal = 8.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = item.snippet,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
