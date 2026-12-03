package com.smallmedia.yoti.nfc

import android.os.SystemClock
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow

/**
 * The single path every card tap takes: the NFC reader and the debug test button both
 * call [onCardSeen], so the test button exercises the same debounce and handling.
 */
class CardEvents(
    private val debouncer: CardDebouncer = CardDebouncer(),
    private val clock: () -> Long = { SystemClock.elapsedRealtime() },
) {
    // A channel rather than a SharedFlow: a tap that launches the app arrives before the
    // view model starts collecting, and a channel holds it until then instead of dropping it.
    private val _events = Channel<String>(capacity = 8, onBufferOverflow = BufferOverflow.DROP_OLDEST)
    val events: Flow<String> = _events.receiveAsFlow()

    /** Safe to call from the NFC binder thread. */
    fun onCardSeen(uid: String) {
        if (debouncer.shouldAccept(uid, clock())) _events.trySend(uid)
    }
}
