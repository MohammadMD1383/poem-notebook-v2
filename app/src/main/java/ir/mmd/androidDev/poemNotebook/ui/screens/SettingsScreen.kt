package ir.mmd.androidDev.poemNotebook.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SdCard
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ir.mmd.androidDev.poemNotebook.ui.translation.Translations
import ir.mmd.androidDev.poemNotebook.ui.viewmodel.PoetryViewModel
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: PoetryViewModel,
    modifier: Modifier = Modifier
) {
    val isFarsi = viewModel.isFarsi
    val context = LocalContext.current
    val scrollState = rememberScrollState()

    // File picker for restoring ZIP backup
    val zipRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            val cacheFile = File(context.cacheDir, "temp_restore_backup.zip")
            try {
                // Copy selected file to cache
                context.contentResolver.openInputStream(it)?.use { input ->
                    FileOutputStream(cacheFile).use { output ->
                        input.copyTo(output)
                    }
                }

                // Trigger restore in database
                viewModel.triggerImportBackup(context, cacheFile) { success ->
                    if (success) {
                        Toast.makeText(context, Translations.get("restore_success", isFarsi), Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(context, Translations.get("restore_failed", isFarsi), Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(context, Translations.get("restore_failed", isFarsi), Toast.LENGTH_LONG).show()
            }
        }
    }

    // File picker for restoring ZIP backup from old version
    val oldVersionRestoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let {
            val cacheFile = File(context.cacheDir, "temp_old_restore_backup.zip")
            try {
                // Copy selected file to cache
                context.contentResolver.openInputStream(it)?.use { input ->
                    FileOutputStream(cacheFile).use { output ->
                        input.copyTo(output)
                    }
                }

                // Trigger restore in database for old version
                viewModel.triggerImportFromOldVersion(context, cacheFile) { success ->
                    if (success) {
                        Toast.makeText(context, if (isFarsi) "نسخه قدیمی با موفقیت وارد شد!" else "Old version imported successfully!", Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(context, if (isFarsi) "خطا در وارد کردن نسخه قدیمی!" else "Failed to import old version database archive.", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(context, if (isFarsi) "خطا در وارد کردن نسخه قدیمی!" else "Failed to import old version database archive.", Toast.LENGTH_LONG).show()
            }
        }
    }

    // State to hold the pending export zip file while the save dialog is open
    var pendingExportZipFile by remember { mutableStateOf<File?>(null) }

    // Save dialog for exporting ZIP backup
    val saveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { destUri ->
        destUri?.let { uri ->
            val zipFile = pendingExportZipFile
            if (zipFile != null && zipFile.exists()) {
                try {
                    context.contentResolver.openOutputStream(uri)?.use { output ->
                        zipFile.inputStream().use { input ->
                            input.copyTo(output)
                        }
                    }
                    Toast.makeText(context, Translations.get("backup_success", isFarsi), Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    e.printStackTrace()
                    Toast.makeText(context, Translations.get("backup_failed", isFarsi), Toast.LENGTH_LONG).show()
                }
            } else {
                Toast.makeText(context, Translations.get("backup_failed", isFarsi), Toast.LENGTH_LONG).show()
            }
            pendingExportZipFile = null
        }
    }

    // Secret Prune All Data Dialog
    if (viewModel.showPruneDialog) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissPruneDialog() },
            title = {
                Text(
                    text = Translations.get("prune_all_data", isFarsi),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = Translations.get("prune_warning", isFarsi),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = Translations.get("prune_confirm_hint", isFarsi),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = viewModel.pruneConfirmText,
                        onValueChange = { viewModel.pruneConfirmText = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("DELETE") }
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.pruneAllData { success ->
                            if (success) {
                                Toast.makeText(context, Translations.get("prune_success", isFarsi), Toast.LENGTH_LONG).show()
                            }
                        }
                    },
                    enabled = viewModel.pruneConfirmText == "DELETE",
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(Translations.get("prune_button", isFarsi))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissPruneDialog() }) {
                    Text(Translations.get("cancel", isFarsi))
                }
            }
        )
    }

    Scaffold(
        modifier = modifier.testTag("settings_screen"),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = Translations.get("settings", isFarsi),
                        modifier = Modifier.clickable { viewModel.onSettingsTitleTap() }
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
        var isVisible by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) {
            isVisible = true
        }
        val alpha by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (isVisible) 1f else 0f,
            animationSpec = androidx.compose.animation.core.tween(durationMillis = 350),
            label = "settings_fade"
        )
        val yOffset by androidx.compose.animation.core.animateDpAsState(
            targetValue = if (isVisible) 0.dp else 24.dp,
            animationSpec = androidx.compose.animation.core.spring(
                dampingRatio = androidx.compose.animation.core.Spring.DampingRatioLowBouncy,
                stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
            ),
            label = "settings_offset"
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(scrollState)
                .graphicsLayer {
                    this.alpha = alpha
                    this.translationY = yOffset.toPx()
                }
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Section 1: Translations/Interface Language
            Text(
                text = Translations.get("language", isFarsi),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        val currentActiveText = if (isFarsi) {
                            "زبان فعال: " + when (viewModel.languageSetting) {
                                "auto" -> "خودکار (سیستم)"
                                "fa" -> "فارسی"
                                else -> "انگلیسی"
                            }
                        } else {
                            "Active Language: " + when (viewModel.languageSetting) {
                                "auto" -> "Auto (Device)"
                                "fa" -> "Persian"
                                else -> "English"
                            }
                        }
                        Text(
                            text = currentActiveText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val options = listOf(
                            Triple("auto", "Auto", "خودکار"),
                            Triple("fa", "Persian", "فارسی"),
                            Triple("en", "English", "English")
                        )

                        options.forEach { (optionCode, englishLabel, farsiLabel) ->
                            val isSelected = viewModel.languageSetting == optionCode
                            val label = if (isFarsi) farsiLabel else englishLabel
                            val containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                            val contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clickable { viewModel.setLanguage(optionCode) }
                                    .testTag("lang_chip_$optionCode"),
                                shape = RoundedCornerShape(20.dp),
                                color = containerColor,
                                contentColor = contentColor,
                                border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: Colors / Theme Toggle
            Text(
                text = Translations.get("theme", isFarsi),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(Translations.get("dark_mode", isFarsi))
                    }
                    Switch(
                        checked = viewModel.darkTheme,
                        onCheckedChange = { viewModel.toggleTheme() },
                        modifier = Modifier.testTag("theme_toggle_switch")
                    )
                }
            }

            // Section 2.5: Date Format Selection
            Text(
                text = if (isFarsi) "فرمت تاریخ" else "Date Format",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Language,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        val currentActiveFormatText = if (isFarsi) {
                            "فرمت فعال: " + when (viewModel.dateFormatSetting) {
                                "persian" -> "شمسی (ایرانی)"
                                else -> "میلادی (انگلیسی)"
                            }
                        } else {
                            "Active Format: " + when (viewModel.dateFormatSetting) {
                                "persian" -> "Georgian (Persian-Hijri)"
                                else -> "Christ (English)"
                            }
                        }
                        Text(
                            text = currentActiveFormatText,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val options = listOf(
                            Triple("persian", "Georgian (Persian-Hijri)", "شمسی (ایرانی)"),
                            Triple("gregorian", "Christ (English)", "میلادی (انگلیسی)")
                        )

                        options.forEach { (optionCode, englishLabel, farsiLabel) ->
                            val isSelected = viewModel.dateFormatSetting == optionCode
                            val label = if (isFarsi) farsiLabel else englishLabel
                            val containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                            val contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent

                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clickable { viewModel.setDateFormat(optionCode) }
                                    .testTag("date_format_chip_$optionCode"),
                                shape = RoundedCornerShape(20.dp),
                                color = containerColor,
                                contentColor = contentColor,
                                border = androidx.compose.foundation.BorderStroke(1.dp, borderColor)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Section 3: Database Portability Backup / Restore (EI-04/EI-07 Required!)
            Text(
                text = if (isFarsi) "مدیریت اطلاعات و پشتیبان‌گیری" else "Backup & Portability Engine",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (isFarsi) "نسخه‌های پشتیبان کامپکت بصورت فایل ZIP رمزنگاری‌نشده صادر می‌شوند که گالری تصاویر و پوشه‌ها را کاملاً حفظ می‌کنند." else "Completely offline ZIP archive backup preserves your nested directory tree, notes, customized tags, and local copied images.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    // Buttons
                    Button(
                        modifier = Modifier.fillMaxWidth().testTag("export_backup_btn"),
                        onClick = {
                            viewModel.triggerExportBackup(context) { zipFile ->
                                if (zipFile != null && zipFile.exists()) {
                                    pendingExportZipFile = zipFile
                                    saveBackupLauncher.launch(zipFile.name)
                                } else {
                                    Toast.makeText(context, Translations.get("backup_failed", isFarsi), Toast.LENGTH_LONG).show()
                                }
                            }
                        }
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(Translations.get("export_backup", isFarsi))
                    }

                    FilledTonalButton(
                        modifier = Modifier.fillMaxWidth().testTag("import_backup_btn"),
                        onClick = {
                            zipRestoreLauncher.launch("application/zip")
                        }
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(Translations.get("import_backup", isFarsi))
                    }

                    FilledTonalButton(
                        modifier = Modifier.fillMaxWidth().testTag("import_old_version_btn"),
                        onClick = {
                            oldVersionRestoreLauncher.launch("application/zip")
                        }
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(Translations.get("import_old_version", isFarsi))
                    }
                }
            }

            // Status message
            if (viewModel.backupStatusMessage.isNotBlank()) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.SdCard, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = viewModel.backupStatusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
