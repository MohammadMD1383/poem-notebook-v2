package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import androidx.activity.BackEventCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.predictiveback.rememberPredictiveBackState
import com.example.ui.screens.ExplorerScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.PoetryViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: PoetryViewModel = viewModel()

            val canGoBack = viewModel.activeScreen != "explorer" || viewModel.currentFolderId != null

            // Predictive back gesture state – tracks the swipe progress in real time.
            val backState = rememberPredictiveBackState(
                enabled = canGoBack,
                onBackInvoked = {
                    when (viewModel.activeScreen) {
                        "explorer" -> {
                            viewModel.navigateUp()
                            viewModel.loadCurrentFolderContents()
                        }
                        "editor" -> viewModel.navigateToScreen("explorer")
                        "search" -> viewModel.navigateToScreen("explorer")
                        "settings" -> viewModel.navigateToScreen("explorer")
                    }
                }
            )

            // Poetic Custom Theme with dynamic toggle
            MyApplicationTheme(darkTheme = viewModel.darkTheme) {
                // RTL / LTR layout mirroring provider
                val layoutDirection = if (viewModel.isFarsi) LayoutDirection.Rtl else LayoutDirection.Ltr
                CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                    val isRtl = layoutDirection == LayoutDirection.Rtl

                    // ── Predictive-back animation parameters ────────────────────────
                    // During a gesture the current screen scales down, translates sideways
                    // and gains rounded corners to "reveal" the destination underneath.
                    val progress = backState.progress
                    val gestureActive = backState.isActive

                    // The swipe direction based on the actual gesture edge:
                    // +1 for left-edge swipe (slide right to reveal from left),
                    // -1 for right-edge swipe (slide left to reveal from right).
                    val swipeSign = if (backState.swipeEdge == BackEventCompat.EDGE_LEFT) 1f else -1f

                    // Scale the outgoing screen down to 92 % at full gesture.
                    val gestureScale = lerp(1f, 0.92f, progress)

                    // Translate the outgoing screen up to 40 % of its width.
                    val gestureTranslationFraction = lerp(0f, swipeSign * 0.40f, progress)

                    // Slightly dim the outgoing screen.
                    val gestureAlpha = lerp(1f, 0.80f, progress)

                    // Corner radius grows from 0 → 28 dp as the gesture progresses.
                    val gestureCornerRadius = lerp(0f, 28f, progress)

                    Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = viewModel.activeScreen,
                            modifier = Modifier.graphicsLayer {
                                if (gestureActive) {
                                    scaleX = gestureScale
                                    scaleY = gestureScale
                                    translationX = gestureTranslationFraction * size.width
                                    alpha = gestureAlpha
                                    shape = RoundedCornerShape(gestureCornerRadius.dp)
                                    clip = true
                                }
                            },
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
                            val screenModifier = Modifier
                            when (screen) {
                                "explorer" -> {
                                    LaunchedEffect(viewModel.currentFolderId) {
                                        viewModel.loadCurrentFolderContents()
                                    }
                                    ExplorerScreen(viewModel = viewModel, modifier = screenModifier)
                                }
                                "editor" -> {
                                    NoteEditorScreen(viewModel = viewModel, modifier = screenModifier)
                                }
                                "search" -> {
                                    SearchScreen(viewModel = viewModel, modifier = screenModifier)
                                }
                                "settings" -> {
                                    SettingsScreen(viewModel = viewModel, modifier = screenModifier)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
