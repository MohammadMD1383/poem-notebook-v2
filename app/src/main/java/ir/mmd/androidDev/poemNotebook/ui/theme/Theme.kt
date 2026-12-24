package ir.mmd.androidDev.poemNotebook.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

enum class AppPalette(val key: String, val light: ColorScheme, val dark: ColorScheme) {
    PARCHMENT("parchment", ParchmentLight, ParchmentDark),
    TURQUOISE("turquoise", TurquoiseLight, TurquoiseDark),
    ROSE("rose", RoseLight, RoseDark),
    LAPIS("lapis", LapisLight, LapisDark),

    /** Colors from the user's wallpaper. The schemes here are only used where Android has no support for it. */
    DYNAMIC("dynamic", ParchmentLight, ParchmentDark);

    val isAvailable: Boolean get() = this != DYNAMIC || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    companion object {
        fun of(key: String?): AppPalette = entries.firstOrNull { it.key == key && it.isAvailable } ?: PARCHMENT
    }
}

val LocalDarkTheme = staticCompositionLocalOf { false }

/** The colors users can give to text, highlights, folders and callouts. Keys are stored, colors are not. */
object Accents {
    private class Accent(val light: Color, val dark: Color, val lightContainer: Color, val darkContainer: Color)

    private val accents = mapOf(
        "amber" to Accent(Color(0xFF8A5A00), Color(0xFFFFC66B), Color(0xFFFFE2A8), Color(0xFF5C4200)),
        "rose" to Accent(Color(0xFFB3264E), Color(0xFFFFB1C1), Color(0xFFFFD9E0), Color(0xFF6E1D35)),
        "violet" to Accent(Color(0xFF7440A8), Color(0xFFDDB8FF), Color(0xFFF0DBFF), Color(0xFF4E2A73)),
        "blue" to Accent(Color(0xFF1F5FA8), Color(0xFFA6C8FF), Color(0xFFD5E3FF), Color(0xFF17457C)),
        "teal" to Accent(Color(0xFF006A66), Color(0xFF7FD5CF), Color(0xFFB9ECE8), Color(0xFF00504D)),
        "green" to Accent(Color(0xFF3B6A1D), Color(0xFFA2D47D), Color(0xFFCDEDB4), Color(0xFF2B4F14))
    )
    val keys: List<String> = accents.keys.toList()

    private fun find(key: String) = accents[key] ?: accents.getValue("amber")
    fun content(key: String, dark: Boolean): Color = find(key).run { if (dark) this.dark else light }
    fun container(key: String, dark: Boolean): Color = find(key).run { if (dark) darkContainer else lightContainer }
    fun keyOf(index: Int): String = keys[index.mod(keys.size)]
}

@Composable
fun MyApplicationTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    palette: AppPalette = AppPalette.PARCHMENT,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        palette == AppPalette.DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> palette.dark
        else -> palette.light
    }

    CompositionLocalProvider(LocalDarkTheme provides darkTheme) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = Typography,
            content = content
        )
    }
}
