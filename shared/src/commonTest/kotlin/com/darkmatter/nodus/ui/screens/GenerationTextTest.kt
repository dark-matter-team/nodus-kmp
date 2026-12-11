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
    fun hoursPerWeekTextUsesSingularForOneHour() {
        assertEquals("1 hr/week", hoursPerWeekText(1))
        assertEquals("12 hrs/week", hoursPerWeekText(12))
    }

    @Test
    fun perDayLabelRoundsToTheNearestMinute() {
        assertEquals("≈ 9 min a day", perDayLabel(1))
        assertEquals("≈ 43 min a day", perDayLabel(5))
        assertEquals("≈ 1 h 26 min a day", perDayLabel(10))
        assertEquals("≈ 2 h a day", perDayLabel(14))
        assertEquals("≈ 5 h 43 min a day", perDayLabel(40))
    }

    @Test
    fun tagAlreadyInGoalIsNotRepeated() {
        assertEquals("Learn devops basics", withExampleTag("Learn devops basics", devOps))
    }
}
