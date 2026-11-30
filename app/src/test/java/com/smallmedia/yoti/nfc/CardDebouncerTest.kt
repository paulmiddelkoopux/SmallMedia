package com.smallmedia.yoti.nfc

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardDebouncerTest {
    @Test
    fun sameCardWithinWindowIsIgnored() {
        val d = CardDebouncer(windowMs = 2_000)
        assertTrue(d.shouldAccept("A", 0))
        assertFalse(d.shouldAccept("A", 1_500))
    }

    @Test
    fun windowCountsFromLastSighting() {
        val d = CardDebouncer(windowMs = 2_000)
        assertTrue(d.shouldAccept("A", 0))
        assertFalse(d.shouldAccept("A", 1_500))
        // 2.5 s after the first tap, but only 1 s after the card was last seen.
        assertFalse(d.shouldAccept("A", 2_500))
        assertTrue(d.shouldAccept("A", 4_600))
    }

    @Test
    fun differentCardIsAcceptedImmediately() {
        val d = CardDebouncer(windowMs = 2_000)
        assertTrue(d.shouldAccept("A", 0))
        assertTrue(d.shouldAccept("B", 100))
        assertTrue(d.shouldAccept("A", 200))
    }
}
