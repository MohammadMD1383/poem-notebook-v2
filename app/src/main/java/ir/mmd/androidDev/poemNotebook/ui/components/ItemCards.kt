package ir.mmd.androidDev.poemNotebook.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import ir.mmd.androidDev.poemNotebook.data.database.FolderEntity
import ir.mmd.androidDev.poemNotebook.data.database.NoteEntity

@Composable
fun FolderCard(
	folder: FolderEntity,
	isFarsi: Boolean,
	onClick: () -> Unit,
	onMenuClick: () -> Unit,
	modifier: Modifier = Modifier
) {
	var isVisible by remember { mutableStateOf(false) }
	LaunchedEffect(Unit) {
		isVisible = true
	}
	val alpha by animateFloatAsState(
		targetValue = if (isVisible) 1f else 0f,
		animationSpec = tween(durationMillis = 300),
		label = "fade"
	)
	val scale by animateFloatAsState(
		targetValue = if (isVisible) 1f else 0.93f,
		animationSpec = spring(
			dampingRatio = Spring.DampingRatioMediumBouncy,
			stiffness = Spring.StiffnessLow
		),
		label = "scale"
	)

	Card(
		modifier = modifier
			.fillMaxWidth()
			.graphicsLayer {
				this.alpha = alpha
				this.scaleX = scale
				this.scaleY = scale
			}
			.clip(RoundedCornerShape(12.dp))
			.clickable(onClick = onClick)
			.testTag("folder_item_${folder.id}"),
		colors = CardDefaults.cardColors(
			containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
		),
		shape = RoundedCornerShape(12.dp)
	) {
		Row(
			modifier = Modifier
				.fillMaxWidth()
				.padding(start = 16.dp, top = 8.dp, end = 8.dp, bottom = 8.dp),
			verticalAlignment = Alignment.CenterVertically,
		) {
			Icon(
				imageVector = Icons.Rounded.Folder,
				contentDescription = null,
				tint = MaterialTheme.colorScheme.primary,
				modifier = Modifier.size(32.dp)
			)

			Spacer(modifier = Modifier.width(16.dp))

			Text(
				text = folder.name,
				fontWeight = FontWeight.Bold,
				fontSize = 17.sp,
				maxLines = 1,
				overflow = TextOverflow.Ellipsis,
				textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left,
				color = MaterialTheme.colorScheme.onSurfaceVariant,
				modifier = Modifier.weight(1f)
			)

			IconButton(
				onClick = onMenuClick,
				modifier = Modifier.testTag("folder_menu_${folder.id}")
			) {
				Icon(
					imageVector = Icons.Rounded.MoreVert,
					contentDescription = "Folder Actions",
					tint = MaterialTheme.colorScheme.onSurfaceVariant
				)
			}
		}
	}
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NoteCard(
	note: NoteEntity,
	isFarsi: Boolean,
	formattedDate: String,
	onClick: () -> Unit,
	onMenuClick: () -> Unit,
	modifier: Modifier = Modifier
) {
	var isVisible by remember { mutableStateOf(false) }
	LaunchedEffect(Unit) {
		isVisible = true
	}
	val alpha by animateFloatAsState(
		targetValue = if (isVisible) 1f else 0f,
		animationSpec = tween(durationMillis = 300),
		label = "fade"
	)
	val scale by animateFloatAsState(
		targetValue = if (isVisible) 1f else 0.93f,
		animationSpec = spring(
			dampingRatio = Spring.DampingRatioMediumBouncy,
			stiffness = Spring.StiffnessLow
		),
		label = "scale"
	)

	Card(
		modifier = modifier
			.fillMaxWidth()
			.graphicsLayer {
				this.alpha = alpha
				this.scaleX = scale
				this.scaleY = scale
			}
			.clip(RoundedCornerShape(12.dp))
			.clickable(onClick = onClick)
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
		) {
			Row(
				modifier = Modifier.fillMaxWidth(),
				verticalAlignment = Alignment.CenterVertically,
			) {
				Icon(
					imageVector = Icons.Rounded.Book,
					contentDescription = null,
					tint = MaterialTheme.colorScheme.secondary,
					modifier = Modifier.size(24.dp)
				)

				Spacer(modifier = Modifier.width(12.dp))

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

				IconButton(
					onClick = onMenuClick,
					modifier = Modifier.testTag("note_menu_${note.id}")
				) {
					Icon(
						imageVector = Icons.Rounded.MoreVert,
						contentDescription = "Note Actions",
						tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
					)
				}
			}

			Spacer(modifier = Modifier.height(8.dp))

			Text(
				text = formattedDate,
				style = MaterialTheme.typography.bodySmall,
				color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
				textAlign = if (isFarsi) TextAlign.Right else TextAlign.Left,
				modifier = Modifier.fillMaxWidth()
			)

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
