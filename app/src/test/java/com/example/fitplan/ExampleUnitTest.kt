package com.example.fitplan

import org.junit.Assert.*
import org.junit.Test
import java.util.Calendar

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

    @Test
    fun groupsWorkoutHistoryByLocalDayAndNewestFirst() {
        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 14)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val recent = WorkoutHistoryEntry(today.timeInMillis, 25, "FBW")
        val earlierToday = WorkoutHistoryEntry(today.timeInMillis - 60 * 60 * 1000L, 20, "Cardio")
        val yesterday = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }.timeInMillis

        val groups = groupHistoryByDay(listOf(yesterday.let { WorkoutHistoryEntry(it, 30, "Siła") }, earlierToday, recent))

        assertEquals(2, groups.size)
        assertEquals(2, groups.first().second.size)
        assertEquals(recent.completedAt, groups.first().second.first().completedAt)
        assertTrue(groups.first().first > groups.last().first)
    }
}
