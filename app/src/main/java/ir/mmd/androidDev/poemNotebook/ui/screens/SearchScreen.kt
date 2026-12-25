package ir.mmd.androidDev.poemNotebook.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Tag
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import ir.mmd.androidDev.poemNotebook.data.model.SearchResultItem
import ir.mmd.androidDev.poemNotebook.data.search.SearchEngine
import ir.mmd.androidDev.poemNotebook.data.utils.DateUtils
import ir.mmd.androidDev.poemNotebook.data.utils.Tags
import ir.mmd.androidDev.poemNotebook.ui.components.*
import ir.mmd.androidDev.poemNotebook.ui.translation.Translations
import ir.mmd.androidDev.poemNotebook.ui.viewmodel.PoetryViewModel

private val searchTypes = listOf("", "TEXT", "VERSE", "CHECKLIST", "TABLE", "IMAGE", "CODE")

@Composable
fun SearchScreen(viewModel: PoetryViewModel, modifier: Modifier = Modifier) {
    val isFarsi = viewModel.isFarsi
    fun tr(key: String) = Translations.get(key, isFarsi)
    val request = viewModel.search
    val focusManager = LocalFocusManager.current
    val focus = remember { FocusRequester() }
    var showOptions by remember { mutableStateOf(false) }
    var showFolders by remember { mutableStateOf(false) }

    // Only on the first visit: coming back from a result should show the results, not the keyboard
    var greeted by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!greeted && request.isBlank) focus.requestFocus()
        greeted = true
    }

    Scaffold(
        modifier = modifier.testTag("search_screen"),
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { AppSnackbarHost(viewModel) },
        topBar = {
            Column(Modifier.statusBarsPadding()) {
                TextField(
                    value = request.query,
                    onValueChange = { query -> viewModel.updateSearch { it.copy(query = query) } },
                    placeholder = { Text(tr("search_hint"), maxLines = 1) },
                    singleLine = true,
                    shape = RoundedCornerShape(50),
                    textStyle = MaterialTheme.typography.bodyLarge.forUserText(),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent
                    ),
                    leadingIcon = {
                        IconButton(onClick = { viewModel.navigateBack() }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr("back"))
                        }
                    },
                    trailingIcon = {
                        Row {
                            if (request.query.isNotEmpty()) {
                                IconButton(onClick = { viewModel.updateSearch { it.copy(query = "") } }) {
                                    Icon(Icons.Rounded.Close, contentDescription = tr("clear"))
                                }
                            }
                            IconButton(onClick = { showOptions = true }, modifier = Modifier.testTag("search_options_button")) {
                                Icon(Icons.Rounded.Tune, contentDescription = tr("search_options"))
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        viewModel.rememberSearch()
                        focusManager.clearFocus()
                    }),
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .widthIn(max = 720.dp)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .focusRequester(focus)
                        .testTag("search_query_input")
                )
                Filters(viewModel, onPickFolder = { showFolders = true })
            }
        }
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)
            ) {
                val results = viewModel.searchResults
                when {
                    request.isBlank -> item(key = "start") { SearchStart(viewModel) }

                    results.isEmpty() -> item(key = "none") {
                        EmptyState(Icons.Rounded.SearchOff, tr("no_results"), tr("no_results_hint"), Modifier.animateItem())
                    }

                    else -> {
                        item(key = "count") {
                            SectionLabel(DateUtils.localizeDigits("${results.size} " + tr(if (results.size == 1) "result_one" else "result_many"), isFarsi))
                        }
                        itemsIndexed(results, key = { _, item -> item.note.id }) { index, item ->
                            ResultCard(
                                viewModel, item,
                                Modifier
                                    .padding(bottom = 2.dp)
                                    .animateItem(),
                                index == 0, index == results.lastIndex
                            )
                        }
                    }
                }
            }
        }
    }

    if (showOptions) SearchOptions(viewModel, onDismiss = { showOptions = false })
    if (showFolders) {
        FolderPickerSheet(
            viewModel = viewModel,
            title = tr("search_in_folder"),
            confirm = tr("choose"),
            initialFolderId = request.folderId,
            onPick = { id -> viewModel.updateSearch { it.copy(folderId = id) } },
            onDismiss = { showFolders = false },
            allowCreate = false
        )
    }
}

@Composable
private fun Filters(viewModel: PoetryViewModel, onPickFolder: () -> Unit) {
    val isFarsi = viewModel.isFarsi
    fun tr(key: String) = Translations.get(key, isFarsi)
    val request = viewModel.search
    val folders by viewModel.allFoldersFlow.collectAsState()
    val tags by viewModel.allTagsFlow.collectAsState()

    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            MenuFilter(
                label = if (request.tag.isBlank()) tr("tags") else "#${request.tag}",
                icon = Icons.Rounded.Tag,
                active = request.tag.isNotBlank(),
                clearLabel = tr("clear"),
                tag = "filter_tag",
                options = tags.map { it to "#$it" },
                emptyLabel = tr("no_tags"),
                onPick = { tag -> viewModel.updateSearch { it.copy(tag = tag) } },
                onClear = { viewModel.updateSearch { it.copy(tag = "") } }
            )
        }
        item {
            val name = folders.firstOrNull { it.id == request.folderId }?.name
            FilterChip(
                selected = request.folderId != null,
                onClick = { if (request.folderId != null) viewModel.updateSearch { it.copy(folderId = null) } else onPickFolder() },
                label = { Text(name ?: tr("filter_by_folder")) },
                leadingIcon = { Icon(Icons.Rounded.Folder, contentDescription = null, modifier = Modifier.size(18.dp)) },
                trailingIcon = if (request.folderId != null) {
                    { Icon(Icons.Rounded.Close, contentDescription = tr("clear"), modifier = Modifier.size(18.dp)) }
                } else null,
                modifier = Modifier.testTag("filter_folder")
            )
        }
        item {
            FilterChip(
                selected = request.favoritesOnly,
                onClick = { viewModel.updateSearch { it.copy(favoritesOnly = !it.favoritesOnly) } },
                label = { Text(tr("favorites")) },
                leadingIcon = { Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("filter_favorites")
            )
        }
        item {
            MenuFilter(
                label = if (request.type.isBlank()) tr("filter_by_type") else tr("type_${request.type}"),
                icon = Icons.Rounded.Category,
                active = request.type.isNotBlank(),
                clearLabel = tr("clear"),
                tag = "filter_type",
                options = searchTypes.filter { it.isNotEmpty() }.map { it to tr("type_$it") },
                emptyLabel = "",
                onPick = { type -> viewModel.updateSearch { it.copy(type = type) } },
                onClear = { viewModel.updateSearch { it.copy(type = "") } }
            )
        }
    }
}

/** A chip that opens a list to choose from, and clears itself with one tap once something is chosen. */
@Composable
private fun MenuFilter(
    label: String,
    icon: ImageVector,
    active: Boolean,
    clearLabel: String,
    tag: String,
    options: List<Pair<String, String>>,
    emptyLabel: String,
    onPick: (String) -> Unit,
    onClear: () -> Unit
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = active,
            onClick = { if (active) onClear() else open = true },
            label = { Text(label, maxLines = 1) },
            leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
            trailingIcon = if (active) {
                { Icon(Icons.Rounded.Close, contentDescription = clearLabel, modifier = Modifier.size(18.dp)) }
            } else null,
            modifier = Modifier.testTag(tag)
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = MaterialTheme.shapes.large) {
            if (options.isEmpty()) DropdownMenuItem(text = { Text(emptyLabel) }, enabled = false, onClick = {})
            options.forEach { (value, text) ->
                DropdownMenuItem(text = { Text(text) }, onClick = {
                    onPick(value)
                    open = false
                })
            }
        }
    }
}

/** Before anything is typed: earlier searches and all tags. */
@Composable
private fun SearchStart(viewModel: PoetryViewModel) {
    val isFarsi = viewModel.isFarsi
    fun tr(key: String) = Translations.get(key, isFarsi)
    val tags by viewModel.allTagsFlow.collectAsState()
    val recent = viewModel.recentSearches

    Column {
        if (recent.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionLabel(tr("recent_searches"), Modifier.weight(1f))
                TextButton(onClick = { viewModel.clearRecentSearches() }, modifier = Modifier.padding(top = 12.dp)) { Text(tr("clear")) }
            }
            ActionList(recent.map { query -> SheetAction(Icons.Rounded.History, query) { viewModel.updateSearch { it.copy(query = query) } } }) { it.onClick() }
        }
        if (tags.isNotEmpty()) {
            SectionLabel(tr("tags"))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tags.take(60).forEach { tag ->
                    FilterChip(selected = false, onClick = { viewModel.updateSearch { it.copy(tag = tag) } }, label = { Text("#$tag") })
                }
            }
        }
        if (recent.isEmpty() && tags.isEmpty()) {
            EmptyState(Icons.Rounded.TravelExplore, tr("search_start_title"), tr("search_start_message"))
        }
    }
}

@Composable
private fun ResultCard(viewModel: PoetryViewModel, item: SearchResultItem, modifier: Modifier, isFirst: Boolean, isLast: Boolean) {
    val isFarsi = viewModel.isFarsi
    val colors = MaterialTheme.colorScheme
    val shape = segmentShape(isFirst, isLast)
    Surface(
        onClick = {
            viewModel.rememberSearch()
            viewModel.openNoteForEditing(item.note.id)
        },
        shape = shape,
        color = colors.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .testTag("result_${item.note.id}")
            .noteBounds(item.note.id)
    ) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            HighlightedText(
                item.note.title.ifBlank { Translations.get("untitled", isFarsi) },
                if (item.note.title.isBlank()) emptyList() else item.titleMatches,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2
            )
            if (item.snippet.isNotBlank()) {
                HighlightedText(item.snippet, item.snippetMatches, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, maxLines = 4)
            }
            FlowRow(
                Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                if (item.parentFolderName.isNotBlank()) {
                    Icon(Icons.Rounded.Folder, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(16.dp))
                    Text(item.parentFolderName, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
                Tags.parse(item.note.tags).forEach { tag ->
                    TagChip(tag, highlighted = tag in item.matchedTags, onClick = { viewModel.updateSearch { it.copy(tag = tag) } })
                }
            }
        }
    }
}

@Composable
private fun SearchOptions(viewModel: PoetryViewModel, onDismiss: () -> Unit) {
    val isFarsi = viewModel.isFarsi
    fun tr(key: String) = Translations.get(key, isFarsi)
    val request = viewModel.search
    val scopes = listOf(
        Triple("scope_title", request.inTitle) { viewModel.updateSearch { it.copy(inTitle = !it.inTitle) } },
        Triple("scope_content", request.inContent) { viewModel.updateSearch { it.copy(inContent = !it.inContent) } },
        Triple("scope_tags", request.inTags) { viewModel.updateSearch { it.copy(inTags = !it.inTags) } },
        Triple("scope_captions", request.inCaptions) { viewModel.updateSearch { it.copy(inCaptions = !it.inCaptions) } }
    )
    AppSheet(onDismiss = onDismiss, title = tr("search_options")) {
        Text(tr("search_fields"), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 8.dp))
        FlowRow(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            scopes.forEach { (key, selected, toggle) ->
                FilterChip(
                    selected = selected,
                    // At least one place to look in has to stay on
                    onClick = { if (!selected || scopes.count { it.second } > 1) toggle() },
                    label = { Text(tr(key)) },
                    leadingIcon = if (selected) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    } else null
                )
            }
        }
        Row(Modifier.padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(tr("regex_search"), style = MaterialTheme.typography.bodyLarge)
                Text(tr("regex_hint"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Switch(
                checked = request.isRegex,
                onCheckedChange = { on -> viewModel.updateSearch { it.copy(isRegex = on) } },
                modifier = Modifier.testTag("regex_toggle_button")
            )
        }
        AnimatedVisibility(request.isRegex && request.query.isNotBlank() && !SearchEngine.isValidRegex(request.query)) {
            Text(tr("regex_invalid"), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(8.dp))
        }
    }
}
