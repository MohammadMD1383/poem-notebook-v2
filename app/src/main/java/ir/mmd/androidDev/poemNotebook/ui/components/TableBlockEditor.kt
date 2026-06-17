package ir.mmd.androidDev.poemNotebook.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

@Composable
fun TableBlockEditor(
	tblData: JSONObject,
	isFarsi: Boolean,
	isEditable: Boolean,
	onTableDataChange: (JSONObject) -> Unit,
	onFocus: () -> Unit = {}
) {
	val rows = remember(tblData) {
		val list = mutableListOf<MutableList<String>>()
		try {
			val cells = tblData.getJSONArray("cells")
			for (r in 0 until cells.length()) {
				val rowCells = cells.getJSONArray(r)
				val rowList = mutableListOf<String>()
				for (c in 0 until rowCells.length()) {
					rowList.add(rowCells.optString(c, ""))
				}
				list.add(rowList)
			}
		} catch (_: Exception) {
			// fallback structure
			list.add(mutableListOf("", ""))
			list.add(mutableListOf("", ""))
		}
		list
	}

	val rowCount = rows.size
	val colCount = if (rowCount > 0) rows[0].size else 0

	Column(
		modifier = Modifier
			.fillMaxWidth()
			.border(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f), RoundedCornerShape(8.dp))
			.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.1f))
			.padding(8.dp)
			.clickable(enabled = isEditable) { onFocus() }
	) {
		// Render Row/Cell Grid
		for (r in 0 until rowCount) {
			Row(modifier = Modifier.fillMaxWidth()) {
				for (c in 0 until colCount) {
					Box(
						modifier = Modifier
							.weight(1f)
							.border(0.5.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
							.padding(6.dp)
					) {
						BasicTextField(
							value = rows[r][c],
							onValueChange = { updatedVal ->
								rows[r][c] = updatedVal
								// Serialize back to JSONObject
								val newTbl = JSONObject()
								val cellsArray = JSONArray()
								for (innerR in 0 until rowCount) {
									val rowArray = JSONArray()
									for (innerC in 0 until colCount) {
										rowArray.put(rows[innerR][innerC])
									}
									cellsArray.put(rowArray)
								}
								newTbl.put("cells", cellsArray)
								onTableDataChange(newTbl)
							},
							readOnly = !isEditable,
							textStyle = TextStyle(fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurface),
							modifier = Modifier
								.fillMaxWidth()
								.onFocusChanged { if (isEditable && it.isFocused) onFocus() }
						)
					}
				}
			}
		}
	}
}

@Suppress("unused")
private fun saveTableChanges(rows: List<List<String>>, onTableDataChange: (JSONObject) -> Unit) {
	val newTbl = JSONObject()
	val cellsArray = JSONArray()
	for (r in rows) {
		val rowArray = JSONArray()
		for (c in r) {
			rowArray.put(c)
		}
		cellsArray.put(rowArray)
	}
	newTbl.put("cells", cellsArray)
	onTableDataChange(newTbl)
}
