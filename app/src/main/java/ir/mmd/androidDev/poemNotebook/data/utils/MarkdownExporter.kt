package ir.mmd.androidDev.poemNotebook.data.utils

import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity
import org.json.JSONObject

object MarkdownExporter {

	fun formatTableToMarkdown(serialized: String): String {
		return try {
			val json = JSONObject(serialized)
			val rows = json.getJSONArray("cells")
			val sb = java.lang.StringBuilder()
			if (rows.length() == 0) return ""

			// Draw header row
			val firstRow = rows.getJSONArray(0)
			sb.append("|")
			for (c in 0 until firstRow.length()) {
				sb.append(" ${firstRow.getString(c)} |")
			}
			sb.append("\n|")
			for (c in 0 until firstRow.length()) {
				sb.append(" --- |")
			}
			sb.append("\n")

			// Draw data rows
			for (r in 1 until rows.length()) {
				val rowCells = rows.getJSONArray(r)
				sb.append("|")
				for (c in 0 until rowCells.length()) {
					sb.append(" ${rowCells.getString(c)} |")
				}
				sb.append("\n")
			}
			sb.toString()
		} catch (_: Exception) {
			"| Error | Rendering | Table |\n|---|---|---|\n| $serialized | | |"
		}
	}

	fun getAsMarkdownString(title: String, tags: String, blocks: List<BlockEntity>): String {
		val sb = java.lang.StringBuilder()
		sb.append("# $title\n\n")
		if (tags.isNotBlank()) {
			sb.append("**Tags**: $tags\n\n")
		}
		sb.append("---\n\n")
		for (b in blocks) {
			when (b.type) {
				"H1" -> sb.append("# ${b.content}\n\n")
				"H2" -> sb.append("## ${b.content}\n\n")
				"H3" -> sb.append("### ${b.content}\n\n")
				"BULLET_LIST" -> sb.append("* ${b.content}\n\n")
				"NUMBER_LIST" -> {
					val num = b.meta ?: "1"
					sb.append("$num. ${b.content}\n\n")
				}

				"BLOCKQUOTE" -> sb.append("> ${b.content}\n\n")
				"CODE" -> {
					val lang = b.meta ?: ""
					sb.append("```$lang\n${b.content}\n```\n\n")
				}

				"TABLE" -> {
					sb.append(formatTableToMarkdown(b.content))
					sb.append("\n\n")
				}

				"DIVIDER" -> sb.append("---\n\n")
				"IMAGE" -> {
					val caption = b.meta ?: ""
					sb.append("![${caption}](${b.content})\n\n")
				}

				else -> sb.append("${b.content}\n\n") // Paragraph
			}
		}
		return sb.toString()
	}
}
