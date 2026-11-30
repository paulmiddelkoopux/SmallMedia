package com.smallmedia.yoti.data.index

import org.junit.Assert.assertEquals
import org.junit.Test

class NaturalOrderTest {
    @Test
    fun numbersSortByValue() {
        val sorted = listOf("10_paard.jpg", "2_koe.jpg", "01_mama.jpg").sortedWith(NaturalOrder)
        assertEquals(listOf("01_mama.jpg", "2_koe.jpg", "10_paard.jpg"), sorted)
    }

    @Test
    fun ignoresCase() {
        val sorted = listOf("track10.mp3", "Track9.mp3", "track1.mp3").sortedWith(NaturalOrder)
        assertEquals(listOf("track1.mp3", "Track9.mp3", "track10.mp3"), sorted)
    }

    @Test
    fun leadingZerosAreStable() {
        val sorted = listOf("1.mp3", "01.mp3", "001.mp3").sortedWith(NaturalOrder)
        assertEquals(listOf("1.mp3", "01.mp3", "001.mp3"), sorted)
    }
}
