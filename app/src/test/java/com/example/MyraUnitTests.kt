package com.example

import com.example.wakeword.WakeWordMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MyraUnitTests {

    @Test
    fun wakeWordMatcher_detectsHeyMyraWithTrailingCommand() {
        val detection = WakeWordMatcher.match("Hey MYRA, lock my phone")
        assertTrue(detection.detected)
        assertEquals("lock my phone", detection.trailingCommand)
    }

    @Test
    fun wakeWordMatcher_detectsHindiWakePhrase() {
        val detection = WakeWordMatcher.match("हे मायरा आज का समय बताओ")
        assertTrue(detection.detected)
        assertEquals("आज का समय बताओ", detection.trailingCommand)
    }

    @Test
    fun wakeWordMatcher_ignoresUnrelatedSpeech() {
        val detection = WakeWordMatcher.match("Please open calendar tomorrow")
        assertFalse(detection.detected)
    }
}
