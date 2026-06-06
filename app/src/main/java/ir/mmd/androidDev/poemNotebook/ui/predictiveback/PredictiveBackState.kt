package ir.mmd.androidDev.poemNotebook.ui.predictiveback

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
 * @property isActive True while the user is actively swiping.
 * @property isCommitted True once the user has released past the threshold – signals that the
 *           completion animation should play and the actual navigation should follow.
 * @property progress 0f (gesture started) → ~1f (gesture almost completed). Clamped 0–1.
 * @property swipeEdge [BackEventCompat.EDGE_LEFT] or [BackEventCompat.EDGE_RIGHT].
 * @property touchX Current horizontal position of the finger during the gesture.
 * @property touchY Current vertical position of the finger during the gesture.
 */
@Stable
class PredictiveBackState {
    var isActive by mutableStateOf(false)
        internal set

    var isCommitted by mutableStateOf(false)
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
        isCommitted = false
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
 * When the gesture is committed (finger released past the threshold), [PredictiveBackState.isCommitted] becomes `true`
 * and [PredictiveBackState.isActive] becomes `false`. The caller should observe [PredictiveBackState.isCommitted] to drive a completion
 * animation and then perform navigation + [PredictiveBackState.reset].
 *
 * @param enabled When false the back gesture is not intercepted.
 */
@Composable
fun rememberPredictiveBackState(
    enabled: Boolean = true,
): PredictiveBackState {
    val state = remember { PredictiveBackState() }
    val backDispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher

    DisposableEffect(backDispatcher, enabled) {
        if (backDispatcher == null) {
            onDispose {}
        } else {
            val callback = object : OnBackPressedCallback(enabled) {
                override fun handleOnBackPressed() {
                    state.isCommitted = true
                    state.isActive = false
                }

                override fun handleOnBackStarted(backEvent: BackEventCompat) {
                    state.isCommitted = false
                    state.isActive = true
                    state.progress = backEvent.progress
                    state.swipeEdge = backEvent.swipeEdge
                    state.touchX = backEvent.touchX
                    state.touchY = backEvent.touchY
                }

                override fun handleOnBackProgressed(backEvent: BackEventCompat) {
                    state.progress = backEvent.progress
                    state.touchX = backEvent.touchX
                    state.touchY = backEvent.touchY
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
