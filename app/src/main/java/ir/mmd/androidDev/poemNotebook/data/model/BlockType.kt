package ir.mmd.androidDev.poemNotebook.data.model

/** Values of BlockEntity.type. They are stored in user databases and backups: never rename one. */
object BlockType {
    const val PARAGRAPH = "PARAGRAPH"
    const val H1 = "H1"
    const val H2 = "H2"
    const val H3 = "H3"
    const val VERSE = "VERSE" // One couplet (beyt): content holds the two hemistichs split by a line break
    const val BULLET_LIST = "BULLET_LIST"
    const val NUMBER_LIST = "NUMBER_LIST"
    const val CHECKLIST = "CHECKLIST" // meta holds one '0' or '1' for each line
    const val BLOCKQUOTE = "BLOCKQUOTE"
    const val CALLOUT = "CALLOUT"
    const val CODE = "CODE"
    const val TABLE = "TABLE"
    const val IMAGE = "IMAGE"
    const val DIVIDER = "DIVIDER"

    val HEADINGS = setOf(H1, H2, H3)
    val LISTS = setOf(BULLET_LIST, NUMBER_LIST, CHECKLIST)
    private val NON_TEXT = setOf(TABLE, IMAGE, DIVIDER)

    /** True when content is prose the user typed. Unknown types (from a newer version) count as text. */
    fun isText(type: String) = type !in NON_TEXT

    /** True when inline formatting applies. */
    fun isRich(type: String) = isText(type) && type != CODE
}
