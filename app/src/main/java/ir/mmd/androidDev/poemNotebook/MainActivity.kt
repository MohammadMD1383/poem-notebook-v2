package ir.mmd.androidDev.poemNotebook

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.BackEventCompat
import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.mmd.androidDev.poemNotebook.ui.predictiveback.rememberPredictiveBackState
import ir.mmd.androidDev.poemNotebook.ui.screens.ExplorerScreen
import ir.mmd.androidDev.poemNotebook.ui.screens.NoteEditorScreen
import ir.mmd.androidDev.poemNotebook.ui.screens.SearchScreen
import ir.mmd.androidDev.poemNotebook.ui.screens.SettingsScreen
import ir.mmd.androidDev.poemNotebook.ui.theme.MyApplicationTheme
import ir.mmd.androidDev.poemNotebook.ui.viewmodel.PoetryViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: PoetryViewModel = viewModel()

            val canGoBack = viewModel.activeScreen != "explorer" || viewModel.currentFolderId != null

            val backState = rememberPredictiveBackState(enabled = canGoBack)

            val completionProgress = remember { Animatable(0f) }
            var suppressBackTransition by remember { mutableStateOf(false) }

            LaunchedEffect(backState.isCommitted) {
                if (backState.isCommitted) {
                    completionProgress.snapTo(0f)
                    completionProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = 280)
                    )
                    suppressBackTransition = true
                    when (viewModel.activeScreen) {
                        "explorer" -> {
                            viewModel.navigateUp()
                            viewModel.loadCurrentFolderContents()
                        }
                        "editor" -> viewModel.navigateToScreen("explorer")
                        "search" -> viewModel.navigateToScreen("explorer")
                        "settings" -> viewModel.navigateToScreen("explorer")
                    }
                    backState.reset()
                    completionProgress.snapTo(0f)
                }
            }

            LaunchedEffect(suppressBackTransition) {
                if (suppressBackTransition) {
                    delay(100.milliseconds)
                    suppressBackTransition = false
                }
            }

            MyApplicationTheme(darkTheme = viewModel.darkTheme) {
                val layoutDirection = if (viewModel.isFarsi) LayoutDirection.Rtl else LayoutDirection.Ltr
                CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                    val isRtl = layoutDirection == LayoutDirection.Rtl

                    val progress = backState.progress
                    val gestureActive = backState.isActive
                    val committed = backState.isCommitted
                    val inGesture = gestureActive || committed

                    val gestureScale = lerp(1f, 0.92f, progress)
                    val gestureAlpha = lerp(1f, 0.80f, progress)
                    val gestureCornerRadius = lerp(0f, 28f, progress)

                    // Pre-compute the gesture shape so we can use it both for
                    // Modifier.clip (actual draw-area clipping) and graphicsLayer visuals.
                    val gestureShape = RoundedCornerShape(gestureCornerRadius.dp)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        // ── Layer 0: Destination screen visible underneath ──────
                        if (inGesture && viewModel.activeScreen != "explorer") {
                            ExplorerScreen(
                                viewModel = viewModel,
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // ── Layer 1: Current screen ────────────────────────────
                        if (inGesture) {
                            // During back gesture: plain Box with clip + graphicsLayer.
                            // Modifier.clip changes the actual draw area so Layer 0 shows
                            // through.  graphicsLayer (WITHOUT clip) only handles
                            // translation / scale / alpha / corner rendering.
                            Box(
                                modifier = Modifier
                                    .graphicsLayer {
                                        scaleX = gestureScale
                                        scaleY = gestureScale
                                        alpha = gestureAlpha
                                        if (gestureActive) {
                                            val fingerOffset = if (backState.swipeEdge == BackEventCompat.EDGE_LEFT) {
                                                backState.touchX
                                            } else {
                                                backState.touchX - size.width
                                            }
                                            translationX = fingerOffset / 10f
                                        } else {
                                            val fraction = completionProgress.value
                                            val committedTouchX = backState.touchX
                                            val startOffset = if (backState.swipeEdge == BackEventCompat.EDGE_LEFT) {
                                                committedTouchX / 10f
                                            } else {
                                                (committedTouchX - size.width) / 10f
                                            }
                                            val endOffset = if (backState.swipeEdge == BackEventCompat.EDGE_LEFT) {
                                                size.width
                                            } else {
                                                -size.width
                                            }
                                            translationX = lerp(startOffset, endOffset, fraction)
                                            val committedProgress = backState.progress
                                            val currentProgress = lerp(committedProgress, 1f, fraction)
                                            scaleX = lerp(1f, 0.92f, currentProgress)
                                            scaleY = lerp(1f, 0.92f, currentProgress)
                                            alpha = lerp(1f, 0.80f, currentProgress)
                                        }
                                    }
                                    .clip(gestureShape)
                            ) {
                                ScreenContent(viewModel = viewModel, screen = viewModel.activeScreen)
                            }
                        } else {
                            // Normal animated screen transitions
                            AnimatedContent(
                                targetState = viewModel.activeScreen,
                                transitionSpec = {
                                    when {
                                        targetState == "settings" -> {
                                            val slideInOffset = if (isRtl) -1f else 1f
                                            (slideInHorizontally(animationSpec = tween(350)) { (it * slideInOffset).toInt() } +
                                                    fadeIn(animationSpec = tween(250)))
                                                .togetherWith(fadeOut(animationSpec = tween(250)))
                                        }
                                        initialState == "settings" -> {
                                            val slideOutOffset = if (isRtl) -1f else 1f
                                            (fadeIn(animationSpec = tween(250)))
                                                .togetherWith(
                                                    slideOutHorizontally(animationSpec = tween(350)) { (it * slideOutOffset).toInt() } +
                                                            fadeOut(animationSpec = tween(250))
                                                )
                                        }
                                        targetState == "editor" || targetState == "search" -> {
                                            (slideInHorizontally(animationSpec = tween(300)) { it } +
                                                    fadeIn(animationSpec = tween(220)))
                                                .togetherWith(
                                                    slideOutHorizontally(animationSpec = tween(300)) { -it } +
                                                            fadeOut(animationSpec = tween(220))
                                                )
                                        }
                                        else -> {
                                            (slideInHorizontally(animationSpec = tween(300)) { -it } +
                                                    fadeIn(animationSpec = tween(220)))
                                                .togetherWith(
                                                    slideOutHorizontally(animationSpec = tween(300)) { it } +
                                                            fadeOut(animationSpec = tween(220))
                                                )
                                        }
                                    }
                                },
                                label = "screen_trans"
                            ) { screen ->
                                ScreenContent(viewModel = viewModel, screen = screen)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ScreenContent(viewModel: PoetryViewModel, screen: String) {
    when (screen) {
        "explorer" -> {
            LaunchedEffect(viewModel.currentFolderId) {
                viewModel.loadCurrentFolderContents()
            }
            ExplorerScreen(viewModel = viewModel, modifier = Modifier)
        }
        "editor" -> NoteEditorScreen(viewModel = viewModel, modifier = Modifier)
        "search" -> SearchScreen(viewModel = viewModel, modifier = Modifier)
        "settings" -> SettingsScreen(viewModel = viewModel, modifier = Modifier)
    }
}
