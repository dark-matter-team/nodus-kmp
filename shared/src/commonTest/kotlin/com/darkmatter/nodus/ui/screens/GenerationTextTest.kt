package com.darkmatter.nodus.ui.screens

import kotlin.test.Test
import kotlin.test.assertEquals

class GenerationTextTest {

    private val devOps = ExampleTag("DevOps", "DevOps")
    private val aiMl = ExampleTag("AI / ML", "AI and Machine Learning")

    @Test
    fun emptyGoalTakesTheTag() {
        assertEquals("AI and Machine Learning", withExampleTag("", aiMl))
        assertEquals("DevOps", withExampleTag("   ", devOps))
    }

    @Test
    fun tagIsAppendedAfterTypedText() {
        assertEquals("Kotlin backend, DevOps", withExampleTag("Kotlin backend", devOps))
        assertEquals("Kotlin backend, DevOps", withExampleTag("Kotlin backend, ", devOps))
    }

    @Test
    fun tagAlreadyInGoalIsNotRepeated() {
        assertEquals("Learn devops basics", withExampleTag("Learn devops basics", devOps))
    }
}
