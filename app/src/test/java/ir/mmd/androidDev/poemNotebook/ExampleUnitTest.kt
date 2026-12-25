package ir.mmd.androidDev.poemNotebook

import ir.mmd.androidDev.poemNotebook.data.database.FolderEntity
import ir.mmd.androidDev.poemNotebook.data.database.NoteEntity
import ir.mmd.androidDev.poemNotebook.data.model.ExplorerItem
import ir.mmd.androidDev.poemNotebook.data.utils.DateUtils
import ir.mmd.androidDev.poemNotebook.data.utils.MarkdownExporter
import ir.mmd.androidDev.poemNotebook.data.utils.MarkdownParser
import org.junit.Assert.*
import org.junit.Test
import java.util.TimeZone

/**
 * Example local unit test, which will execute on the development machine (host).
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
class ExampleUnitTest {
	@Test
	fun addition_isCorrect() {
		assertEquals(4, 2 + 2)
	}

	@Test
	fun testExplorerItemSortingAndReordering() {
		// 1. Arrange a list of folders and notes with manual orderIndex values
		val folder1 = FolderEntity(id = 10, name = "Folder A", orderIndex = 0)
		val folder2 = FolderEntity(id = 20, name = "Folder B", orderIndex = 2)
		val note1 = NoteEntity(id = 100, title = "Note A", orderIndex = 1)
		val note2 = NoteEntity(id = 200, title = "Note B", orderIndex = 3)

		val currentFolders = listOf(folder1, folder2)
		val currentNotes = listOf(note1, note2)

		// Merge and sort as done in UI/ViewModel
		val mergedList = (currentFolders.map { ExplorerItem.Folder(it) } + currentNotes.map { ExplorerItem.Note(it) })
			.sortedBy { it.orderIndex }
			.toMutableList()

		// Verify initial sort order is Folder A (0), Note A (1), Folder B (2), Note B (3)
		assertEquals(10L, mergedList[0].id)
		assertEquals(100L, mergedList[1].id)
		assertEquals(20L, mergedList[2].id)
		assertEquals(200L, mergedList[3].id)

		// 2. Perform swap: move Note A (index 1) to the end (index 3)
		val fromIndex = 1
		val toIndex = 3
		val movedItem = mergedList.removeAt(fromIndex)
		mergedList.add(toIndex, movedItem)

		// Assign new orderIndex values sequentially based on their index in the list
		val updatedFolders = mutableListOf<FolderEntity>()
		val updatedNotes = mutableListOf<NoteEntity>()

		mergedList.forEachIndexed { index, item ->
			when (item) {
				is ExplorerItem.Folder -> {
					updatedFolders.add(item.folder.copy(orderIndex = index))
				}

				is ExplorerItem.Note -> {
					updatedNotes.add(item.note.copy(orderIndex = index))
				}
			}
		}

		// After reorder, the list order should be: Folder A (0), Folder B (1), Note B (2), Note A (3)
		assertEquals(4, mergedList.size)
		assertEquals(10L, mergedList[0].id) // Folder A
		assertEquals(20L, mergedList[1].id) // Folder B
		assertEquals(200L, mergedList[2].id) // Note B
		assertEquals(100L, mergedList[3].id) // Note A

		// Verify assigned order indices
		val folderA = updatedFolders.find { it.id == 10L }!!
		val folderB = updatedFolders.find { it.id == 20L }!!
		val noteB = updatedNotes.find { it.id == 200L }!!
		val noteA = updatedNotes.find { it.id == 100L }!!

		assertEquals(0, folderA.orderIndex)
		assertEquals(1, folderB.orderIndex)
		assertEquals(2, noteB.orderIndex)
		assertEquals(3, noteA.orderIndex)
	}

	@Test
	fun testDateUtils() {
		val zone = TimeZone.getDefault()
		TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tehran"))
		val timestamp = 1700000000000L // Nov 15 2023
		val gregorianDate = DateUtils.formatNoteDate(timestamp, "gregorian")
		assertTrue(gregorianDate.contains("2023/11/15"))

		val persianDate = DateUtils.formatNoteDate(timestamp, "persian")
		assertTrue(persianDate.contains("1402/08/24"))
		TimeZone.setDefault(zone)
	}

	@Test
	fun testMarkdownParserAndExporter() {
		val md = "# Title\n\nSome paragraph text.\n\n* Bullet item"
		val blocks = MarkdownParser.parseMarkdownToBlocks(md)
		assertEquals(3, blocks.size)
		assertEquals("H1", blocks[0].type)
		assertEquals("Title", blocks[0].content)
		assertEquals("PARAGRAPH", blocks[1].type)
		assertEquals("Some paragraph text.", blocks[1].content)
		assertEquals("BULLET_LIST", blocks[2].type)
		assertEquals("Bullet item", blocks[2].content)

		val exportedMd = MarkdownExporter.getAsMarkdownString("Title", "tag1,tag2", blocks)
		assertTrue(exportedMd.contains("# Title"))
		assertTrue(exportedMd.contains("**Tags**: tag1,tag2"))
		assertTrue(exportedMd.contains("Some paragraph text."))
		assertTrue(exportedMd.contains("* Bullet item"))
	}
}
