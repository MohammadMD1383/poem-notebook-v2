package ir.mmd.androidDev.poemNotebook

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.SeekableTransitionState
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import ir.mmd.androidDev.poemNotebook.ui.components.LocalNoteTransition
import ir.mmd.androidDev.poemNotebook.ui.components.NoteTransition
import ir.mmd.androidDev.poemNotebook.ui.screens.ExplorerScreen
import ir.mmd.androidDev.poemNotebook.ui.screens.NoteEditorScreen
import ir.mmd.androidDev.poemNotebook.ui.screens.SearchScreen
import ir.mmd.androidDev.poemNotebook.ui.screens.SettingsScreen
import ir.mmd.androidDev.poemNotebook.ui.screens.TrashScreen
import ir.mmd.androidDev.poemNotebook.ui.theme.MyApplicationTheme
import ir.mmd.androidDev.poemNotebook.ui.viewmodel.PoetryViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val viewModel: PoetryViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // After a rotation the intent is delivered again, but its text was already imported
        if (savedInstanceState == null) receiveSharedText(intent)
        setContent {
            val darkTheme = when (viewModel.themeMode) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }
            // Status bar icons have to follow the theme of the app, which can differ from the system's
            LaunchedEffect(darkTheme) {
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }
            PoemNotebookApp(viewModel, darkTheme)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        receiveSharedText(intent)
    }

    override fun onStop() {
        super.onStop()
        viewModel.flushSave()
    }

    private fun receiveSharedText(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()
        if (!text.isNullOrBlank()) viewModel.importSharedText(intent.getStringExtra(Intent.EXTRA_SUBJECT), text)
    }
}

/** Depth decides the direction of a screen change: deeper screens come in on top. */
private data class ScreenEntry(val name: String, val depth: Int)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PoemNotebookApp(viewModel: PoetryViewModel, darkTheme: Boolean) {
    MyApplicationTheme(darkTheme = darkTheme, palette = viewModel.palette) {
        val layoutDirection = if (viewModel.isFarsi) LayoutDirection.Rtl else LayoutDirection.Ltr
        CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
            val stack = viewModel.screenStack
            val current = ScreenEntry(stack.last(), stack.size)
            val scope = rememberCoroutineScope()
            val seekable = remember { SeekableTransitionState(current) }
            val transition = rememberTransition(seekable, label = "screens")
            val savedStates = rememberSaveableStateHolder()

            LaunchedEffect(current) { seekable.animateTo(current) }

            PredictiveBackHandler(enabled = stack.size > 1 || viewModel.currentFolderId != null) { gesture ->
                val previous = stack.getOrNull(stack.lastIndex - 1)?.let { ScreenEntry(it, stack.size - 1) }
                try {
                    gesture.collect { if (previous != null) seekable.seekTo(it.progress, previous) }
                    viewModel.navigateBack()
                } catch (e: CancellationException) {
                    // The finger went back: let the screen settle where it was
                    scope.launch { seekable.animateTo(current) }
                    throw e
                }
            }

            SharedTransitionLayout(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.surface)
            ) {
                val motion = MaterialTheme.motionScheme
                transition.AnimatedContent(
                    transitionSpec = {
                        val forward = targetState.depth >= initialState.depth
                        val toSide = if (layoutDirection == LayoutDirection.Rtl) -1 else 1
                        val transform: ContentTransform = if (forward) {
                            (slideInHorizontally(motion.defaultSpatialSpec()) { toSide * it / 5 } + fadeIn(motion.defaultEffectsSpec()))
                                .togetherWith(scaleOut(motion.defaultSpatialSpec(), 0.96f) + fadeOut(motion.fastEffectsSpec()))
                        } else {
                            (scaleIn(motion.defaultSpatialSpec(), 0.96f) + fadeIn(motion.defaultEffectsSpec()))
                                .togetherWith(slideOutHorizontally(motion.defaultSpatialSpec()) { toSide * it / 5 } + fadeOut(motion.fastEffectsSpec()))
                        }
                        transform.apply { targetContentZIndex = targetState.depth.toFloat() }
                    }
                ) { entry ->
                    savedStates.SaveableStateProvider(entry.name) {
                        CompositionLocalProvider(
                            LocalNoteTransition provides NoteTransition(this@SharedTransitionLayout, this@AnimatedContent)
                        ) {
                            Box(Modifier.fillMaxSize()) {
                                when (entry.name) {
                                    "editor" -> NoteEditorScreen(viewModel)
                                    "search" -> SearchScreen(viewModel)
                                    "settings" -> SettingsScreen(viewModel)
                                    "trash" -> TrashScreen(viewModel)
                                    else -> ExplorerScreen(viewModel)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
