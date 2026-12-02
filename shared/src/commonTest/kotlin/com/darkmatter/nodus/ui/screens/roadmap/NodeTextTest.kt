package com.darkmatter.nodus.ui.screens.roadmap

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NodeTextTest {

    @Test
    fun minutesAreShownInHoursAndMinutes() {
        assertEquals("45 min", formatMinutes(45))
        assertEquals("2 h", formatMinutes(120))
        assertEquals("1 h 30 min", formatMinutes(90))
        assertEquals("0 min", formatMinutes(-5))
    }

    @Test
    fun onlyWebLinksAreOpened() {
        assertTrue(isWebLink("https://docs.python.org"))
        assertTrue(isWebLink(" HTTP://example.com "))
        assertFalse(isWebLink("javascript:alert(1)"))
        assertFalse(isWebLink("file:///etc/passwd"))
        assertFalse(isWebLink(""))
    }
}
