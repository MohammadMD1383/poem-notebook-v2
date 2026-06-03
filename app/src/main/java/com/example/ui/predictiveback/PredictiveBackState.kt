package com.example.ui.predictiveback

import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.activity.BackEventCompat

/**
 * Holds the state of an in-progress predictive back gesture.
 *
 * @property isActive True while the user is actively performing the back gesture.
 * @property progress 0f (gesture started) → ~1f (gesture almost completed). Clamped 0–1.
 * @property swipeEdge [BackEventCompat.EDGE_LEFT] or [BackEventCompat.EDGE_RIGHT].
 * @property touchX Horizontal position of the finger when the gesture started.
 * @property touchY Vertical position of the finger when the gesture started.
 */
@Stable
class PredictiveBackState {
    var isActive by mutableStateOf(false)
        internal set

    var progress by mutableFloatStateOf(0f)
        internal set

    var swipeEdge by mutableIntStateOf(BackEventCompat.EDGE_LEFT)
        internal set

    var touchX by mutableFloatStateOf(0f)
        internal set

    var touchY by mutableFloatStateOf(0f)
        internal set

    internal fun reset() {
        isActive = false
        progress = 0f
        swipeEdge = BackEventCompat.EDGE_LEFT
        touchX = 0f
        touchY = 0f
    }
}

/**
 * A composable that registers a predictive back callback on the current [androidx.activity.ComponentActivity]
 * and writes gesture progress into the returned [PredictiveBackState].
 *
 * @param enabled When false the back gesture is not intercepted.
 * @param onBackInvoked Called once when the gesture is committed (finger lifted past threshold).
 */
@Composable
fun rememberPredictiveBackState(
    enabled: Boolean = true,
    onBackInvoked: () -> Unit,
): PredictiveBackState {
    val state = remember { PredictiveBackState() }
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

    DisposableEffect(backDispatcher, enabled, onBackInvoked) {
        if (backDispatcher == null) {
            onDispose {}
        } else {
            val callback = object : OnBackPressedCallback(enabled) {
                // Required abstract method – called when the gesture is committed.
                override fun handleOnBackPressed() {
                    state.reset()
                    onBackInvoked()
                }

                override fun handleOnBackStarted(backEvent: BackEventCompat) {
                    state.isActive = true
                    state.progress = backEvent.progress
                    state.swipeEdge = backEvent.swipeEdge
                    state.touchX = backEvent.touchX
                    state.touchY = backEvent.touchY
                }

                override fun handleOnBackProgressed(backEvent: BackEventCompat) {
                    state.progress = backEvent.progress
                }

                override fun handleOnBackCancelled() {
                    state.reset()
                }
            }
            backDispatcher.addCallback(callback)
            onDispose { callback.remove() }
        }
    }

    return state
}
