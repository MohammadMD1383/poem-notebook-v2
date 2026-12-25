package ir.mmd.androidDev.poemNotebook.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.sp
import ir.mmd.androidDev.poemNotebook.R

val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)
val NotoNaskh = FontFamily(
    Font(R.font.noto_naskh_regular, FontWeight.Normal),
    Font(R.font.noto_naskh_bold, FontWeight.Bold)
)
val NotoNastaliq = FontFamily(Font(R.font.noto_nastaliq_regular, FontWeight.Normal))

/** Fonts for the text of poems. Nastaliq hangs far below the line and needs much more height. */
enum class ReaderFont(val key: String, val family: FontFamily, val lineHeight: Float) {
    VAZIR("vazir", Vazirmatn, 1.85f),
    NASKH("naskh", NotoNaskh, 1.9f),
    NASTALIQ("nastaliq", NotoNastaliq, 2.7f),
    SYSTEM("system", FontFamily.Default, 1.7f);

    companion object {
        fun of(key: String?): ReaderFont = entries.firstOrNull { it.key == key } ?: VAZIR
    }
}

// Letter spacing has to be zero everywhere: any other value pulls joined Persian letters apart
private fun TextStyle.persian(weight: FontWeight? = null) = copy(
    fontFamily = Vazirmatn,
    letterSpacing = 0.sp,
    fontWeight = weight ?: fontWeight,
    lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)
)

val Typography = Typography().run {
    copy(
        displayLarge = displayLarge.persian(FontWeight.Bold),
        displayMedium = displayMedium.persian(FontWeight.Bold),
        displaySmall = displaySmall.persian(FontWeight.Bold),
        headlineLarge = headlineLarge.persian(FontWeight.Bold),
        headlineMedium = headlineMedium.persian(FontWeight.Bold),
        headlineSmall = headlineSmall.persian(FontWeight.Bold),
        titleLarge = titleLarge.persian(FontWeight.Bold),
        titleMedium = titleMedium.persian(FontWeight.Bold),
        titleSmall = titleSmall.persian(FontWeight.Medium),
        bodyLarge = bodyLarge.persian(),
        bodyMedium = bodyMedium.persian(),
        bodySmall = bodySmall.persian(),
        labelLarge = labelLarge.persian(FontWeight.Medium),
        labelMedium = labelMedium.persian(FontWeight.Medium),
        labelSmall = labelSmall.persian(FontWeight.Medium)
    )
}
