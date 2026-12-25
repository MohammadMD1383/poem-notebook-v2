package ir.mmd.androidDev.poemNotebook.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.HistoryEdu
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumFlexibleTopAppBar
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import ir.mmd.androidDev.poemNotebook.BuildConfig
import ir.mmd.androidDev.poemNotebook.data.repository.ImportMode
import ir.mmd.androidDev.poemNotebook.data.utils.DateUtils
import ir.mmd.androidDev.poemNotebook.ui.components.*
import ir.mmd.androidDev.poemNotebook.ui.theme.AppPalette
import ir.mmd.androidDev.poemNotebook.ui.theme.LocalDarkTheme
import ir.mmd.androidDev.poemNotebook.ui.theme.ReaderFont
import ir.mmd.androidDev.poemNotebook.ui.translation.Translations
import ir.mmd.androidDev.poemNotebook.ui.utils.copyToCache
import ir.mmd.androidDev.poemNotebook.ui.utils.writeDocument
import ir.mmd.androidDev.poemNotebook.ui.viewmodel.PoetryViewModel
import kotlinx.coroutines.launch
import java.io.File

private class PendingImport(val file: File, val isOldVersion: Boolean)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(viewModel: PoetryViewModel, modifier: Modifier = Modifier) {
    val isFarsi = viewModel.isFarsi
    fun tr(key: String) = Translations.get(key, isFarsi)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var pendingImport by remember { mutableStateOf<PendingImport?>(null) }
    var pendingExport by remember { mutableStateOf<File?>(null) }
    var confirmUndoRestore by remember { mutableStateOf(false) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()

    @Composable
    fun archivePicker(isOldVersion: Boolean) = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) scope.launch {
            val file = copyToCache(context, uri, if (isOldVersion) "temp_old_restore_backup.zip" else "temp_restore_backup.zip")
            if (file != null) pendingImport = PendingImport(file, isOldVersion) else viewModel.showMessage(tr("file_unreadable"))
        }
    }

    val backupPicker = archivePicker(isOldVersion = false)
    val oldVersionPicker = archivePicker(isOldVersion = true)
    val saveBackup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val file = pendingExport
        pendingExport = null
        if (uri != null && file != null) scope.launch {
            viewModel.showMessage(tr(if (writeDocument(context, uri, file)) "backup_success" else "backup_failed"))
            file.delete()
        }
    }

    Scaffold(
        modifier = modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .testTag("settings_screen"),
        containerColor = MaterialTheme.colorScheme.surface,
        snackbarHost = { AppSnackbarHost(viewModel) },
        topBar = {
            MediumFlexibleTopAppBar(
                title = {
                    Text(tr("settings"), modifier = Modifier.clickable(interactionSource = null, indication = null) { viewModel.onSettingsTitleTap() })
                },
                navigationIcon = {
                    IconButton(onClick = { viewModel.navigateBack() }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = tr("back"))
                    }
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { padding ->
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            Column(
                Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(padding)
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SectionLabel(tr("appearance"))
                SettingCard(Icons.Rounded.DarkMode, tr("theme"), isFirst = true) {
                    Choices(
                        listOf("system" to tr("system_mode"), "light" to tr("light_mode"), "dark" to tr("dark_mode")),
                        viewModel.themeMode, "theme_chip"
                    ) { viewModel.changeThemeMode(it) }
                }
                SettingCard(Icons.Rounded.Palette, tr("palette")) { PaletteChoices(viewModel) }
                SettingCard(Icons.Rounded.Language, tr("language")) {
                    Choices(
                        listOf("auto" to tr("language_auto"), "fa" to "فارسی", "en" to "English"),
                        viewModel.languageSetting, "lang_chip"
                    ) { viewModel.setLanguage(it) }
                }
                SettingCard(Icons.Rounded.CalendarMonth, tr("calendar"), isLast = true) {
                    Choices(
                        listOf("persian" to tr("calendar_persian"), "gregorian" to tr("calendar_gregorian")),
                        viewModel.dateFormatSetting, "date_format_chip"
                    ) { viewModel.setDateFormat(it) }
                }

                SectionLabel(tr("reading"))
                SettingCard(Icons.Rounded.TextFields, tr("reader_font"), isFirst = true, isLast = true) { ReaderSettings(viewModel) }

                SectionLabel(tr("data"))
                AnimatedVisibility(viewModel.isBusy) {
                    LinearWavyProgressIndicator(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    )
                }
                ActionRow(Icons.Rounded.Save, tr("export_backup"), tr("export_backup_hint"), "export_backup_btn", isFirst = true, enabled = !viewModel.isBusy) {
                    viewModel.exportBackup { file ->
                        pendingExport = file
                        saveBackup.launch(file.name)
                    }
                }
                ActionRow(Icons.Rounded.Restore, tr("import_backup"), tr("import_backup_hint"), "import_backup_btn", enabled = !viewModel.isBusy) {
                    backupPicker.launch("application/zip")
                }
                ActionRow(Icons.Rounded.HistoryEdu, tr("import_old_version"), tr("import_old_version_hint"), "import_old_version_btn", enabled = !viewModel.isBusy) {
                    oldVersionPicker.launch("application/zip")
                }
                if (viewModel.hasSafetyCopy) {
                    ActionRow(Icons.AutoMirrored.Rounded.Undo, tr("undo_restore"), tr("undo_restore_hint"), "undo_restore_btn", enabled = !viewModel.isBusy) {
                        confirmUndoRestore = true
                    }
                }
                ActionRow(Icons.Rounded.Delete, tr("trash"), tr("trash_hint"), "trash_btn", isLast = true) { viewModel.navigateToScreen("trash") }

                Text(
                    tr("app_name") + " " + DateUtils.localizeDigits(BuildConfig.VERSION_NAME, isFarsi),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp)
                )
            }
        }
    }

    pendingImport?.let { pending -> ImportSheet(viewModel, pending, onDismiss = { pendingImport = null }) }
    if (confirmUndoRestore) {
        ConfirmDialog(
            tr("undo_restore"), tr("undo_restore_message"), tr("undo_restore"), isFarsi, destructive = false,
            onConfirm = { viewModel.undoLastRestore() }, onDismiss = { confirmUndoRestore = false }
        )
    }
    if (viewModel.showPruneDialog) PruneDialog(viewModel)
}

@Composable
private fun SettingCard(icon: ImageVector, title: String, isFirst: Boolean = false, isLast: Boolean = false, content: @Composable () -> Unit) {
    Surface(shape = segmentShape(isFirst, isLast), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    hint: String,
    tag: String,
    isFirst: Boolean = false,
    isLast: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = segmentShape(isFirst, isLast),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(
            Modifier
                .heightIn(min = 72.dp)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A connected button group: one of a few options, side by side. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Choices(options: List<Pair<String, String>>, selected: String, tag: String, onSelect: (String) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { i, (value, label) ->
            ToggleButton(
                checked = value == selected,
                onCheckedChange = { onSelect(value) },
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("${tag}_$value")
            ) {
                Text(label, maxLines = 1, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
private fun PaletteChoices(viewModel: PoetryViewModel) {
    val dark = LocalDarkTheme.current
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        AppPalette.entries.filter { it.isAvailable }.forEach { palette ->
            val scheme = if (dark) palette.dark else palette.light
            val isSelected = viewModel.palette == palette
            val name = Translations.get("palette_${palette.key}", viewModel.isFarsi)
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.widthIn(min = 60.dp)) {
                ColorDot(
                    color = if (palette == AppPalette.DYNAMIC) MaterialTheme.colorScheme.surfaceContainerHighest else scheme.primary,
                    selected = isSelected,
                    description = "palette_${palette.key}",
                    onClick = { viewModel.changePalette(palette) },
                    modifier = Modifier.size(52.dp)
                ) {
                    when {
                        palette == AppPalette.DYNAMIC -> Icon(Icons.Rounded.Wallpaper, contentDescription = name, tint = MaterialTheme.colorScheme.onSurface)
                        isSelected -> Icon(Icons.Rounded.Check, contentDescription = name, tint = scheme.onPrimary)
                    }
                }
                Text(name, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

/** Font and size for the text of poems, with a line of verse to judge them by. Also shown inside a note. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderSettings(viewModel: PoetryViewModel) {
    val isFarsi = viewModel.isFarsi
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            ReaderFont.entries.forEachIndexed { i, font ->
                val isSelected = viewModel.readerFont == font
                Surface(
                    shape = if (isSelected) androidx.compose.foundation.shape.RoundedCornerShape(20.dp) else segmentShape(i == 0, i == ReaderFont.entries.lastIndex),
                    color = if (isSelected) colors.primaryContainer else colors.surfaceContainerHighest,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("font_${font.key}")
                ) {
                    Row(
                        Modifier
                            .selectable(selected = isSelected, role = Role.RadioButton) { viewModel.changeReaderFont(font) }
                            .heightIn(min = 60.dp)
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(Translations.get("font_${font.key}", isFarsi), style = MaterialTheme.typography.labelLarge)
                        val size = MaterialTheme.typography.bodyLarge.fontSize * viewModel.readerScale
                        Text(
                            "بشنو این نی چون شکایت می‌کند",
                            style = MaterialTheme.typography.bodyLarge.copy(
                                fontFamily = font.family,
                                fontWeight = FontWeight.Normal,
                                fontSize = size,
                                lineHeight = size * font.lineHeight
                            ),
                            textAlign = TextAlign.End,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(Translations.get("text_size", isFarsi), style = MaterialTheme.typography.labelLarge)
            Slider(
                value = viewModel.readerScale,
                onValueChange = { viewModel.changeReaderScale(it) },
                valueRange = 0.8f..1.8f,
                steps = 9,
                modifier = Modifier
                    .weight(1f)
                    .testTag("reader_scale")
            )
            Text(DateUtils.localizeDigits("${Math.round(viewModel.readerScale * 100)}%", isFarsi), style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Nothing is imported before the user chose between adding to the notebook and replacing it. */
@Composable
private fun ImportSheet(viewModel: PoetryViewModel, pending: PendingImport, onDismiss: () -> Unit) {
    fun tr(key: String) = Translations.get(key, viewModel.isFarsi)
    fun run(mode: ImportMode) =
        if (pending.isOldVersion) viewModel.importOldVersion(pending.file, mode) else viewModel.importBackup(pending.file, mode)

    AppSheet(onDismiss = onDismiss, title = tr("import_how")) { close ->
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            ActionRow(Icons.Rounded.Restore, tr("import_merge"), tr("import_merge_hint"), "import_merge", isFirst = true) { close { run(ImportMode.MERGE) } }
            ActionRow(Icons.Rounded.Save, tr("import_replace"), tr("import_replace_hint"), "import_replace", isLast = true) { close { run(ImportMode.REPLACE) } }
        }
    }
}

@Composable
private fun PruneDialog(viewModel: PoetryViewModel) {
    fun tr(key: String) = Translations.get(key, viewModel.isFarsi)
    AlertDialog(
        onDismissRequest = { viewModel.dismissPruneDialog() },
        title = { Text(tr("prune_all_data"), color = MaterialTheme.colorScheme.error) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(tr("prune_warning"))
                Text(tr("prune_confirm_hint"), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = viewModel.pruneConfirmText,
                    onValueChange = { viewModel.pruneConfirmText = it },
                    singleLine = true,
                    placeholder = { Text("DELETE") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { viewModel.pruneAllData() },
                enabled = viewModel.pruneConfirmText == "DELETE",
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error, contentColor = MaterialTheme.colorScheme.onError)
            ) { Text(tr("prune_button")) }
        },
        dismissButton = { TextButton(onClick = { viewModel.dismissPruneDialog() }) { Text(tr("cancel")) } }
    )
}
