package ir.mmd.androidDev.poemNotebook.data.utils

import ir.mmd.androidDev.poemNotebook.data.database.BlockEntity

object MarkdownParser {

	fun parseMarkdownToBlocks(md: String, alignments: List<String?> = emptyList()): List<BlockEntity> {
		val lines = md.lines()
		val blocks = mutableListOf<BlockEntity>()
		var inCode = false
		var codeContent = java.lang.StringBuilder()
		var codeLang = ""
		val paragraphBuffer = mutableListOf<String>()
		var alignmentIdx = 0

		fun nextAlignment(): String? {
			return if (alignmentIdx < alignments.size) alignments[alignmentIdx++] else null
		}

		fun flushParagraph() {
			if (paragraphBuffer.isNotEmpty()) {
				blocks.add(
					BlockEntity(
						noteId = 0,
						type = "PARAGRAPH",
						content = paragraphBuffer.joinToString("\n"),
						orderIndex = blocks.size,
						alignment = nextAlignment()
					)
				)
				paragraphBuffer.clear()
			}
		}

		for (line in lines) {
			val trimmed = line.trim()
			if (trimmed.startsWith("```")) {
				flushParagraph()
				if (inCode) {
					blocks.add(
						BlockEntity(
							noteId = 0,
							type = "CODE",
							content = codeContent.toString().trimEnd(),
							orderIndex = blocks.size,
							meta = codeLang
						)
					)
					inCode = false
					codeContent = java.lang.StringBuilder()
					codeLang = ""
				} else {
					inCode = true
					codeLang = trimmed.substring(3).trim()
				}
				continue
			}

			if (inCode) {
				codeContent.append(line).append("\n")
				continue
			}

			if (trimmed.isEmpty()) {
				flushParagraph()
				continue
			}

			when {
				trimmed.startsWith("# ") -> {
					flushParagraph()
					blocks.add(BlockEntity(noteId = 0, type = "H1", content = trimmed.substring(2).trim(), orderIndex = blocks.size, alignment = nextAlignment()))
				}

				trimmed.startsWith("## ") -> {
					flushParagraph()
					blocks.add(BlockEntity(noteId = 0, type = "H2", content = trimmed.substring(3).trim(), orderIndex = blocks.size, alignment = nextAlignment()))
				}

				trimmed.startsWith("### ") -> {
					flushParagraph()
					blocks.add(BlockEntity(noteId = 0, type = "H3", content = trimmed.substring(4).trim(), orderIndex = blocks.size, alignment = nextAlignment()))
				}

				trimmed.startsWith("> ") -> {
					flushParagraph()
					blocks.add(BlockEntity(noteId = 0, type = "BLOCKQUOTE", content = trimmed.substring(2).trim(), orderIndex = blocks.size, alignment = nextAlignment()))
				}

				trimmed.startsWith("* ") || trimmed.startsWith("- ") -> {
					flushParagraph()
					blocks.add(BlockEntity(noteId = 0, type = "BULLET_LIST", content = trimmed.substring(2).trim(), orderIndex = blocks.size, alignment = nextAlignment()))
				}

				trimmed.firstOrNull()?.isDigit() == true && trimmed.contains(". ") -> {
					flushParagraph()
					val dotIdx = trimmed.indexOf(". ")
					val num = trimmed.substring(0, dotIdx).trim()
					val text = trimmed.substring(dotIdx + 2).trim()
					blocks.add(BlockEntity(noteId = 0, type = "NUMBER_LIST", content = text, orderIndex = blocks.size, meta = num, alignment = nextAlignment()))
				}

				trimmed == "---" || trimmed == "***" -> {
					flushParagraph()
					blocks.add(BlockEntity(noteId = 0, type = "DIVIDER", content = "", orderIndex = blocks.size))
				}

				trimmed.startsWith("![") && trimmed.contains("](") && trimmed.endsWith(")") -> {
					flushParagraph()
					val capIdx = trimmed.indexOf("]")
					val caption = trimmed.substring(2, capIdx)
					val url = trimmed.substring(capIdx + 2, trimmed.length - 1)
					blocks.add(BlockEntity(noteId = 0, type = "IMAGE", content = url, orderIndex = blocks.size, meta = caption))
				}

				else -> {
					// Regular paragraph text — accumulate consecutive lines
					paragraphBuffer.add(line)
				}
			}
		}

		flushParagraph()

		if (blocks.isEmpty()) {
			blocks.add(BlockEntity(noteId = 0, type = "PARAGRAPH", content = "", orderIndex = 0))
		}
		return blocks
	}
}
