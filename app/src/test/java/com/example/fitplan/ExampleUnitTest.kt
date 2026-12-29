package com.example.fitplan

import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun detectsAnExplicitExerciseCount() {
        assertEquals(3, requestedExerciseCount("FBW: 3 ćwiczenia, 10 minut"))
    }

    @Test
    fun detectsExerciseCountWrittenAsAWord() {
        assertEquals(3, requestedExerciseCount("FBW, trzy ćwiczenia na 10 minut"))
    }

    @Test
    fun leavesCountUnspecifiedWhenUserDoesNotMentionIt() {
        assertNull(requestedExerciseCount("FBW na 10 minut"))
    }

    @Test
    fun formatsExerciseAndSetCountsInPolish() {
        assertEquals("1 ćwiczenie", exerciseCountLabel(1))
        assertEquals("3 ćwiczenia", exerciseCountLabel(3))
        assertEquals("5 ćwiczeń", exerciseCountLabel(5))
        assertEquals("1 seria", setCountLabel(1))
        assertEquals("3 serie", setCountLabel(3))
    }
}
