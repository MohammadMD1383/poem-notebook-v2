package ir.mmd.androidDev.poemNotebook.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle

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
						withStyle(
							SpanStyle(
								background = highlightColor,
								color = highlightTextColor,
								fontWeight = FontWeight.Bold
							)
						) {
							append(text.substring(range.first, range.last + 1))
						}
						lastIndex = range.last + 1
					}
					if (lastIndex < text.length) {
						append(text.substring(lastIndex))
					}
				} catch (_: Exception) {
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
