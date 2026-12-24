package ir.mmd.androidDev.poemNotebook.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ir.mmd.androidDev.poemNotebook.ui.translation.Translations
import ir.mmd.androidDev.poemNotebook.ui.viewmodel.PoetryViewModel

/** The way back up from a nested folder, on one line that scrolls to the current folder. */
@Composable
fun Breadcrumbs(viewModel: PoetryViewModel, modifier: Modifier = Modifier) {
    val stack = viewModel.folderStackByBreadcrumbs
    val scroll = rememberScrollState()
    LaunchedEffect(stack.size, scroll.maxValue) { scroll.animateScrollTo(scroll.maxValue) }

    Row(modifier = modifier.horizontalScroll(scroll), verticalAlignment = Alignment.CenterVertically) {
        TextButton(onClick = { viewModel.navigateToBreadcrumbIndex(-1) }, contentPadding = PaddingValues(horizontal = 12.dp)) {
            Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(Translations.get("breadcrumb_home", viewModel.isFarsi), modifier = Modifier.padding(start = 6.dp))
        }
        stack.forEachIndexed { index, folder ->
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(18.dp)
            )
            TextButton(
                onClick = { viewModel.navigateToBreadcrumbIndex(index) },
                enabled = index != stack.lastIndex,
                contentPadding = PaddingValues(horizontal = 12.dp)
            ) {
                Text(folder.name, maxLines = 1)
            }
        }
    }
}
