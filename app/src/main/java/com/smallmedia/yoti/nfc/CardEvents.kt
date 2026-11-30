package com.smallmedia.yoti.nfc

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * The single path every card tap takes: the NFC reader and the debug test button both
 * call [onCardSeen], so the test button exercises the same debounce and handling.
 */
class CardEvents(
    private val debouncer: CardDebouncer = CardDebouncer(),
    private val clock: () -> Long = { SystemClock.elapsedRealtime() },
) {
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    /** Safe to call from the NFC binder thread. */
    fun onCardSeen(uid: String) {
        if (debouncer.shouldAccept(uid, clock())) _events.tryEmit(uid)
    }
}
