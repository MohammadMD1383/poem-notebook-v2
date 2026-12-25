package ir.mmd.androidDev.poemNotebook

import ir.mmd.androidDev.poemNotebook.data.utils.DateUtils
import ir.mmd.androidDev.poemNotebook.data.utils.Tags
import ir.mmd.androidDev.poemNotebook.ui.translation.Translations
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Instant
import java.util.TimeZone

class TextUtilsTest {
    private val zone = TimeZone.getDefault()

    @Before
    fun setZone() = TimeZone.setDefault(TimeZone.getTimeZone("UTC"))

    @After
    fun resetZone() = TimeZone.setDefault(zone)

    private fun persian(date: String) = DateUtils.formatNoteDate(Instant.parse(date + "T12:00:00Z").toEpochMilli(), "persian")

    @Test
    fun `Persian dates around the new year`() {
        assertTrue(persian("2021-03-20").contains("1399/12/30")) // leap year
        assertTrue(persian("2021-03-21").contains("1400/01/01"))
        assertTrue(persian("2025-03-20").contains("1403/12/30")) // leap year
        assertTrue(persian("2025-03-21").contains("1404/01/01"))
        assertTrue(persian("2029-03-19").contains("1407/12/29"))
        assertTrue(persian("2029-03-20").contains("1408/01/01"))
        assertTrue(persian("2030-03-20").contains("1408/12/30")) // leap year after a gap of five
        assertTrue(persian("2026-12-24").contains("1405/10/03"))
    }

    @Test
    fun `tags are split cleaned and never doubled`() {
        assertEquals(listOf("حافظ", "غزل", "نو"), Tags.parse("#حافظ، غزل ,, حافظ,\nنو"))
        assertEquals("a,b", Tags.join(listOf(" a", "#b", "A")))
    }

    @Test
    fun `both languages have the same texts`() {
        assertEquals(Translations.fa.keys, Translations.en.keys)
    }
}
