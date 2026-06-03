package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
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

            // Handle back tap/back gesture dynamically based on screen and directory depths
            BackHandler(enabled = viewModel.activeScreen != "explorer" || viewModel.currentFolderId != null) {
                when (viewModel.activeScreen) {
                    "explorer" -> {
                        viewModel.navigateUp()
                        viewModel.loadCurrentFolderContents()
                    }
                    "editor" -> {
                        viewModel.navigateToScreen("explorer")
                    }
                    "search" -> {
                        viewModel.navigateToScreen("explorer")
                    }
                    "settings" -> {
                        viewModel.navigateToScreen("explorer")
                    }
                }
            }

            // Poetic Custom Theme with dynamic toggle
            MyApplicationTheme(darkTheme = viewModel.darkTheme) {
                // RTL / LTR layout mirroring provider
                val layoutDirection = if (viewModel.isFarsi) LayoutDirection.Rtl else LayoutDirection.Ltr
                CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
                    val isRtl = layoutDirection == LayoutDirection.Rtl

                    androidx.compose.foundation.layout.Box(modifier = Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = viewModel.activeScreen,
                            transitionSpec = {
                                when {
                                    targetState == "settings" -> {
                                        // Settings slides in from LD end; current screen fades out
                                        val slideInOffset = if (isRtl) -1f else 1f
                                        (slideInHorizontally(animationSpec = tween(350)) { (it * slideInOffset).toInt() } +
                                                fadeIn(animationSpec = tween(250)))
                                            .togetherWith(fadeOut(animationSpec = tween(250)))
                                    }
                                    initialState == "settings" -> {
                                        // Current screen fades in; settings slides out to LD end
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

