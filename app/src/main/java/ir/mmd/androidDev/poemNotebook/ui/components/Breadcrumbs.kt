package ir.mmd.androidDev.poemNotebook.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import ir.mmd.androidDev.poemNotebook.ui.translation.Translations
import ir.mmd.androidDev.poemNotebook.ui.viewmodel.PoetryViewModel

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
		TextButton(
			onClick = { viewModel.navigateToBreadcrumbIndex(-1) },
			contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
		) {
			Icon(Icons.Rounded.Home, contentDescription = "Home", modifier = Modifier.size(16.dp))
			Spacer(modifier = Modifier.width(4.dp))
			Text(
				text = Translations.get("breadcrumb_home", isFarsi),
				style = MaterialTheme.typography.bodyMedium,
				fontWeight = if (viewModel.currentFolderId == null) FontWeight.Bold else FontWeight.Normal
			)
		}

		stack.forEachIndexed { index, folder ->
			Icon(
				imageVector = if (isFarsi) Icons.AutoMirrored.Rounded.KeyboardArrowLeft else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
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
