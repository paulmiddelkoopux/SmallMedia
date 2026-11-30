package com.smallmedia.yoti.nfc

/**
 * Ignores the same card within [windowMs] of the last time it was seen. Measured from the
 * last sighting, not the first, because a card resting on the phone can drop out of the
 * field and come back repeatedly.
 */
class CardDebouncer(private val windowMs: Long = DEFAULT_WINDOW_MS) {
    private var lastUid: String? = null
    private var lastSeenAt: Long = 0L

    @Synchronized
    fun shouldAccept(uid: String, nowMs: Long): Boolean {
        val accept = uid != lastUid || nowMs - lastSeenAt >= windowMs
        lastUid = uid
        lastSeenAt = nowMs
        return accept
    }

    companion object {
        const val DEFAULT_WINDOW_MS = 2_000L
    }
}
