package ir.mmd.androidDev.poemNotebook.ui.utils

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle

class BulletListVisualTransformation(private val bulletColor: Color, private val isRtl: Boolean) : VisualTransformation {
	override fun filter(text: AnnotatedString): TransformedText {
		val originalText = text.text
		val prefix = if (isRtl) "  •" else "•  "
		val prefixLen = prefix.length

		val lines = originalText.split("\n")
		val transformedBuilder = AnnotatedString.Builder()

		val originalToTransformed = IntArray(originalText.length + 1)

		var currentTransformedOffset = 0
		var currentOriginalOffset = 0

		lines.forEachIndexed { index, line ->
			transformedBuilder.withStyle(SpanStyle(color = bulletColor, fontWeight = FontWeight.Bold)) {
				append(prefix)
			}
			currentTransformedOffset += prefixLen

			for (char in line) {
				originalToTransformed[currentOriginalOffset] = currentTransformedOffset
				transformedBuilder.append(char)
				currentTransformedOffset++
				currentOriginalOffset++
			}

			if (index < lines.size - 1) {
				originalToTransformed[currentOriginalOffset] = currentTransformedOffset
				transformedBuilder.append('\n')
				currentTransformedOffset++
				currentOriginalOffset++
			}
		}
		originalToTransformed[currentOriginalOffset] = currentTransformedOffset

		val transformedAnnotatedString = transformedBuilder.toAnnotatedString()
		val transformedString = transformedAnnotatedString.text

		val transformedToOriginal = IntArray(transformedString.length + 1)
		var originalPtr = 0
		for (i in 0..transformedString.length) {
			while (originalPtr < originalToTransformed.size - 1 && originalToTransformed[originalPtr + 1] <= i) {
				originalPtr++
			}
			transformedToOriginal[i] = originalPtr
		}

		val offsetMapping = object : OffsetMapping {
			override fun originalToTransformed(offset: Int): Int {
				val clamped = offset.coerceIn(0, originalText.length)
				return originalToTransformed[clamped]
			}

			override fun transformedToOriginal(offset: Int): Int {
				val clamped = offset.coerceIn(0, transformedString.length)
				return transformedToOriginal[clamped]
			}
		}

		return TransformedText(transformedAnnotatedString, offsetMapping)
	}
}

class NumberListVisualTransformation(private val startNumStr: String, private val numberColor: Color, private val isRtl: Boolean) : VisualTransformation {
	override fun filter(text: AnnotatedString): TransformedText {
		val originalText = text.text
		val startNum = startNumStr.toIntOrNull() ?: 1

		val lines = originalText.split("\n")
		val transformedBuilder = AnnotatedString.Builder()

		val originalToTransformed = IntArray(originalText.length + 1)

		var currentTransformedOffset = 0
		var currentOriginalOffset = 0

		lines.forEachIndexed { index, line ->
			val num = startNum + index
			val prefix = "$num.  "
			val prefixLen = prefix.length

			transformedBuilder.withStyle(SpanStyle(color = numberColor, fontWeight = FontWeight.Bold)) {
				append(prefix)
			}
			currentTransformedOffset += prefixLen

			for (char in line) {
				originalToTransformed[currentOriginalOffset] = currentTransformedOffset
				transformedBuilder.append(char)
				currentTransformedOffset++
				currentOriginalOffset++
			}

			if (index < lines.size - 1) {
				originalToTransformed[currentOriginalOffset] = currentTransformedOffset
				transformedBuilder.append('\n')
				currentTransformedOffset++
				currentOriginalOffset++
			}
		}
		originalToTransformed[currentOriginalOffset] = currentTransformedOffset

		val transformedAnnotatedString = transformedBuilder.toAnnotatedString()
		val transformedString = transformedAnnotatedString.text

		val transformedToOriginal = IntArray(transformedString.length + 1)
		var originalPtr = 0
		for (i in 0..transformedString.length) {
			while (originalPtr < originalToTransformed.size - 1 && originalToTransformed[originalPtr + 1] <= i) {
				originalPtr++
			}
			transformedToOriginal[i] = originalPtr
		}

		val offsetMapping = object : OffsetMapping {
			override fun originalToTransformed(offset: Int): Int {
				val clamped = offset.coerceIn(0, originalText.length)
				return originalToTransformed[clamped]
			}

			override fun transformedToOriginal(offset: Int): Int {
				val clamped = offset.coerceIn(0, transformedString.length)
				return transformedToOriginal[clamped]
			}
		}

		return TransformedText(transformedAnnotatedString, offsetMapping)
	}
}
