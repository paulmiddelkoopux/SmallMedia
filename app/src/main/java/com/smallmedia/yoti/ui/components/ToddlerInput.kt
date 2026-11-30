package com.smallmedia.yoti.ui.components

import android.os.SystemClock
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput

/**
 * Toddler-proof tap: fires on release inside the control, ignores gestures where a second
 * finger or a palm joined, and accepts at most one tap per [throttleMs].
 */
fun Modifier.toddlerTap(
    enabled: Boolean = true,
    throttleMs: Long = 500L,
    onTap: () -> Unit,
): Modifier = composed {
    val latestOnTap by rememberUpdatedState(onTap)
    var lastTapAt by remember { mutableLongStateOf(0L) }
    if (!enabled) {
        this
    } else {
        this.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                var multiTouch = false
                var lastChange: PointerInputChange? = null
                while (true) {
                    val event = awaitPointerEvent()
                    if (event.changes.size > 1) multiTouch = true
                    lastChange = event.changes.firstOrNull()
                    if (event.changes.none { it.pressed }) break
                }
                val up = lastChange
                if (up != null) {
                    val inside = up.position.x in 0f..size.width.toFloat() &&
                        up.position.y in 0f..size.height.toFloat()
                    val now = SystemClock.uptimeMillis()
                    if (!multiTouch && inside && now - lastTapAt >= throttleMs) {
                        lastTapAt = now
                        latestOnTap()
                    }
                }
            }
        }
    }
}

/** Fires once a single finger has stayed down for [holdMs]. Used for hidden adult-only corners. */
fun Modifier.longHold(holdMs: Long, onHold: () -> Unit): Modifier = composed {
    val latestOnHold by rememberUpdatedState(onHold)
    this.pointerInput(holdMs) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            val released = withTimeoutOrNull(holdMs) { waitForUpOrCancellation() }
            if (released == null) latestOnHold()
        }
    }
}
