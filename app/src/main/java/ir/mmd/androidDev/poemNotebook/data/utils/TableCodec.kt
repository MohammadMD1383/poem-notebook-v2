package ir.mmd.androidDev.poemNotebook.data.utils

import org.json.JSONArray
import org.json.JSONObject

/** Table blocks keep their cells as {"cells": [["a", "b"], ...]} in BlockEntity.content. */
object TableCodec {
    val EMPTY = listOf(listOf("", ""), listOf("", ""))

    fun encode(rows: List<List<String>>): String {
        val cells = JSONArray()
        rows.forEach { row -> cells.put(JSONArray(row)) }
        return JSONObject().put("cells", cells).toString()
    }

    /** Null when the content is not a table, so callers never overwrite data they could not read. */
    fun decodeOrNull(content: String): List<List<String>>? {
        if (content.isBlank()) return EMPTY
        return try {
            val cells = JSONObject(content).getJSONArray("cells")
            val rows = (0 until cells.length()).map { r ->
                val row = cells.getJSONArray(r)
                (0 until row.length()).map { c -> row.optString(c, "") }
            }
            val width = rows.maxOfOrNull { it.size } ?: 0
            if (width == 0) EMPTY else rows.map { it + List(width - it.size) { "" } }
        } catch (_: Exception) {
            null
        }
    }
}
