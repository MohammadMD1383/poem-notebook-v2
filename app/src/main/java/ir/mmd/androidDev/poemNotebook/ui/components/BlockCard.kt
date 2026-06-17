package ir.mmd.androidDev.poemNotebook.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity
import ir.mmd.androidDev.poemNotebook.ui.translation.Translations
import ir.mmd.androidDev.poemNotebook.ui.utils.BulletListVisualTransformation
import ir.mmd.androidDev.poemNotebook.ui.utils.NumberListVisualTransformation
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

@Composable
fun BlockCard(
	block: BlockEntity,
	isFarsi: Boolean,
	isFocused: Boolean,
	isEditable: Boolean,
	onContentChange: (String) -> Unit,
	onMetaChange: (String) -> Unit,
	onFocus: () -> Unit
) {
	// Determine layout directions
	val blockIsRtl = when (block.isRtl) {
		true -> true
		false -> false
		null -> {
			// Auto detection algorithm (check if first strong char is Persian/Arabic)
			val firstChar = block.content.trim().firstOrNull() ?: ' '
			firstChar.code in 0x0600..0x06FF || firstChar.code in 0x0750..0x077F || firstChar.code in 0xFB50..0xFDFF || firstChar.code in 0xFE70..0xFEFF
		}
	}
	val defaultAlignment = if (blockIsRtl) TextAlign.Right else TextAlign.Left
	val blockAlignment = when (block.alignment) {
		"LEFT" -> TextAlign.Left
		"CENTER" -> TextAlign.Center
		"RIGHT" -> TextAlign.Right
		else -> defaultAlignment
	}

	Card(
		modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = isEditable) { onFocus() }
            .border(
                width = if (isFocused && isEditable) 1.5.dp else 0.dp,
                color = if (isFocused && isEditable) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else Color.Transparent,
                shape = RoundedCornerShape(8.dp)
            ),
		colors = CardDefaults.cardColors(containerColor = Color.Transparent)
	) {
		val blockLayoutDirection = if (blockIsRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
		CompositionLocalProvider(LocalLayoutDirection provides blockLayoutDirection) {
			Column(
				modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
			) {
				// RENDER INDIVIDUAL BLOCK TYPE
				when (block.type) {
					"H1" -> {
						BasicTextField(
							value = block.content,
							onValueChange = onContentChange,
							readOnly = !isEditable,
							modifier = Modifier
                                .fillMaxWidth()
                                .testTag("block_input_h1")
                                .onFocusChanged { if (isEditable && it.isFocused) onFocus() },
							textStyle = MaterialTheme.typography.headlineLarge.copy(
								fontWeight = FontWeight.Bold,
								color = MaterialTheme.colorScheme.onBackground,
								textAlign = blockAlignment,
								letterSpacing = 0.sp
							)
						)
					}

					"H2" -> {
						BasicTextField(
							value = block.content,
							onValueChange = onContentChange,
							readOnly = !isEditable,
							modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { if (isEditable && it.isFocused) onFocus() },
							textStyle = MaterialTheme.typography.headlineMedium.copy(
								fontWeight = FontWeight.Bold,
								color = MaterialTheme.colorScheme.onBackground,
								textAlign = blockAlignment,
								letterSpacing = 0.sp
							)
						)
					}

					"H3" -> {
						BasicTextField(
							value = block.content,
							onValueChange = onContentChange,
							readOnly = !isEditable,
							modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { if (isEditable && it.isFocused) onFocus() },
							textStyle = MaterialTheme.typography.titleLarge.copy(
								fontWeight = FontWeight.Bold,
								color = MaterialTheme.colorScheme.onBackground,
								textAlign = blockAlignment,
								letterSpacing = 0.sp
							)
						)
					}

					"BULLET_LIST" -> {
						val primaryColor = MaterialTheme.colorScheme.primary
						BasicTextField(
							value = block.content,
							onValueChange = onContentChange,
							readOnly = !isEditable,
							modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { if (isEditable && it.isFocused) onFocus() },
							textStyle = MaterialTheme.typography.bodyLarge.copy(
								color = MaterialTheme.colorScheme.onBackground,
								textAlign = blockAlignment,
								letterSpacing = 0.sp
							),
							visualTransformation = BulletListVisualTransformation(bulletColor = primaryColor, isRtl = blockIsRtl)
						)
					}

					"NUMBER_LIST" -> {
						val primaryColor = MaterialTheme.colorScheme.primary
						BasicTextField(
							value = block.content,
							onValueChange = onContentChange,
							readOnly = !isEditable,
							modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { if (isEditable && it.isFocused) onFocus() },
							textStyle = MaterialTheme.typography.bodyLarge.copy(
								color = MaterialTheme.colorScheme.onBackground,
								textAlign = blockAlignment,
								letterSpacing = 0.sp
							),
							visualTransformation = NumberListVisualTransformation(startNumStr = block.meta ?: "1", numberColor = primaryColor, isRtl = blockIsRtl)
						)
					}

					"BLOCKQUOTE" -> {
						// Styled as an elegant Persian verse block with gold left/right border
						val tertiaryColor = MaterialTheme.colorScheme.tertiary
						Box(
							modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.05f), shape = RoundedCornerShape(6.dp))
                                .drawBehind {
                                    val barWidth = 3.dp.toPx()
                                    if (blockIsRtl) {
                                        // Draw on the far right edge of the container
                                        drawRect(
                                            color = tertiaryColor,
                                            topLeft = Offset(size.width - barWidth, 0f),
                                            size = Size(barWidth, size.height)
                                        )
                                    } else {
                                        // Draw on the far left edge of the container
                                        drawRect(
                                            color = tertiaryColor,
                                            topLeft = Offset(0f, 0f),
                                            size = Size(barWidth, size.height)
                                        )
                                    }
                                }
                                .padding(
                                    start = if (blockIsRtl) 16.dp else 20.dp,
                                    end = if (blockIsRtl) 20.dp else 16.dp,
                                    top = 12.dp,
                                    bottom = 12.dp
                                )
						) {
							BasicTextField(
								value = block.content,
								onValueChange = onContentChange,
								readOnly = !isEditable,
								modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged { if (isEditable && it.isFocused) onFocus() },
								textStyle = MaterialTheme.typography.bodyLarge.copy(
									fontStyle = FontStyle.Italic,
									color = MaterialTheme.colorScheme.onBackground,
									textAlign = blockAlignment,
									letterSpacing = 0.5.sp
								)
							)
						}
					}

					"CODE" -> {
						// Code Block view
						val codeLanguage = block.meta ?: "kotlin"
						var showLangMenu by remember { mutableStateOf(false) }

						Card(
							modifier = Modifier
                                .fillMaxWidth()
                                .border(0.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp)),
							colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
						) {
							Column(modifier = Modifier.padding(12.dp)) {
								Row(
									modifier = Modifier.fillMaxWidth(),
									horizontalArrangement = Arrangement.SpaceBetween,
									verticalAlignment = Alignment.CenterVertically
								) {
									Button(
										onClick = { showLangMenu = true },
										enabled = isEditable,
										colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surface)
									) {
										Text(
											codeLanguage,
											color = if (isEditable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
											fontFamily = FontFamily.Monospace,
											fontSize = 12.sp
										)
									}

									if (showLangMenu) {
										val langs = listOf("kotlin", "java", "python", "html", "css", "javascript", "bash", "sql")
										DropdownMenu(expanded = showLangMenu, onDismissRequest = { showLangMenu = false }) {
											langs.forEach { l ->
												DropdownMenuItem(
													text = { Text(l) },
													onClick = {
														onMetaChange(l)
														showLangMenu = false
													}
												)
											}
										}
									}
								}
								Spacer(modifier = Modifier.height(8.dp))
								BasicTextField(
									value = block.content,
									onValueChange = onContentChange,
									readOnly = !isEditable,
									modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { if (isEditable && it.isFocused) onFocus() },
									textStyle = TextStyle(
										fontFamily = FontFamily.Monospace,
										fontSize = 14.sp,
										color = MaterialTheme.colorScheme.primary,
										textAlign = TextAlign.Left
									)
								)
							}
						}
					}

					"TABLE" -> {
						// Simple table parser & editor
						val tblData = remember(block.content) {
							try {
								if (block.content.isBlank()) {
									JSONObject("""{"cells":[["",""],["",""]]}""")
								} else {
									JSONObject(block.content)
								}
							} catch (_: Exception) {
								JSONObject("""{"cells":[["",""],["",""]]}""")
							}
						}

						TableBlockEditor(
							tblData = tblData,
							isFarsi = isFarsi,
							isEditable = isEditable,
							onTableDataChange = { updated ->
								onContentChange(updated.toString())
							},
							onFocus = onFocus
						)
					}

					"DIVIDER" -> {
						HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
					}

					"IMAGE" -> {
						val context = LocalContext.current
						val launcher = rememberLauncherForActivityResult(
							contract = ActivityResultContracts.GetContent()
						) { uri: Uri? ->
							uri?.let {
								// Copy custom selected original media into local app media files
								val destFile = File(File(context.filesDir, "media"), "img_${System.currentTimeMillis()}.jpg")
								if (destFile.parentFile?.exists() != true) destFile.parentFile?.mkdirs()
								try {
									context.contentResolver.openInputStream(it)?.use { input ->
										FileOutputStream(destFile).use { output ->
											input.copyTo(output)
										}
									}
									onContentChange(destFile.absolutePath)
								} catch (_: Exception) {
								}
							}
						}

						Column(
							modifier = Modifier.fillMaxWidth(),
							horizontalAlignment = Alignment.CenterHorizontally
						) {
							if (block.content.isNotBlank() && File(block.content).exists()) {
								AsyncImage(
									model = File(block.content),
									contentDescription = null,
									modifier = Modifier
                                        .fillMaxWidth()
                                        .height(200.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable(enabled = isEditable) { onFocus() }
								)
							} else {
								if (isEditable) {
									// Empty state placeholder
									Box(
										modifier = Modifier
                                            .fillMaxWidth()
                                            .height(130.dp)
                                            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(8.dp))
                                            .clickable {
                                                onFocus()
                                                launcher.launch("image/*")
                                            },
										contentAlignment = Alignment.Center
									) {
										Column(horizontalAlignment = Alignment.CenterHorizontally) {
											Icon(Icons.Rounded.CloudUpload, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
											Spacer(modifier = Modifier.height(8.dp))
											Text(Translations.get("select_image", isFarsi), fontSize = 13.sp, color = MaterialTheme.colorScheme.primary)
										}
									}
								}
							}

							if (isEditable || (block.meta ?: "").isNotEmpty()) {
								Spacer(modifier = Modifier.height(8.dp))
								BasicTextField(
									value = block.meta ?: "",
									onValueChange = onMetaChange,
									readOnly = !isEditable,
									modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged { if (isEditable && it.isFocused) onFocus() },
									textStyle = MaterialTheme.typography.bodySmall.copy(
										color = MaterialTheme.colorScheme.onBackground,
										textAlign = blockAlignment,
										letterSpacing = 0.sp
									),
									decorationBox = { innerTextField ->
										Box(
											modifier = Modifier.fillMaxWidth(),
											contentAlignment = if (blockAlignment == TextAlign.Center) Alignment.Center else if (blockIsRtl) Alignment.CenterEnd else Alignment.CenterStart
										) {
											if ((block.meta ?: "").isEmpty() && isEditable) {
												Text(
													text = Translations.get("image_caption", isFarsi),
													style = MaterialTheme.typography.bodySmall,
													color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
													textAlign = blockAlignment,
													modifier = Modifier.fillMaxWidth()
												)
											}
											innerTextField()
										}
									}
								)
							}
						}
					}

					else -> { // DEFAULT PARAGRAPH
						BasicTextField(
							value = block.content,
							onValueChange = onContentChange,
							readOnly = !isEditable,
							modifier = Modifier
                                .fillMaxWidth()
                                .testTag("block_input_paragraph")
                                .onFocusChanged { if (isEditable && it.isFocused) onFocus() },
							textStyle = MaterialTheme.typography.bodyLarge.copy(
								color = MaterialTheme.colorScheme.onBackground,
								textAlign = blockAlignment,
								letterSpacing = 0.sp
							),
							decorationBox = { innerTextField ->
								Box(
									modifier = Modifier.fillMaxWidth(),
									contentAlignment = if (blockAlignment == TextAlign.Center) Alignment.Center else if (blockIsRtl) Alignment.CenterEnd else Alignment.CenterStart
								) {
									if (block.content.isEmpty() && isEditable) {
										Text(
											text = "متن بند یا شعر...",
											style = MaterialTheme.typography.bodyLarge,
											color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f),
											textAlign = blockAlignment,
											modifier = Modifier.fillMaxWidth()
										)
									}
									innerTextField()
								}
							}
						)
					}
				}
			}
		}
	}
}
