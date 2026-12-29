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

    @Test
    fun weekNavigationAndDailyCountsUseMondayThroughSunday() {
        val thursday = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 8, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val monday = weekStartFor(thursday.timeInMillis)
        val nextWeek = shiftWeekStart(monday, 1)
        val mondayCalendar = Calendar.getInstance().apply { timeInMillis = monday }
        val entries = listOf(
            WorkoutHistoryEntry(monday + 60 * 60 * 1000L, 30, "FBW"),
            WorkoutHistoryEntry(monday + 3 * 24 * 60 * 60 * 1000L, 25, "Cardio"),
            WorkoutHistoryEntry(monday + 3 * 24 * 60 * 60 * 1000L + 60 * 60 * 1000L, 35, "Siła"),
        )

        assertEquals(Calendar.MONDAY, mondayCalendar.get(Calendar.DAY_OF_WEEK))
        assertEquals(monday, weekBoundsFor(monday).first)
        assertTrue(nextWeek > monday)
        assertEquals(listOf(1, 0, 0, 2, 0, 0, 0), dailyWorkoutCounts(entries, monday))
    }

    @Test
    fun selectedCalendarDayFiltersHistoryToThatDate() {
        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val first = WorkoutHistoryEntry(today.timeInMillis, 25, "FBW")
        val second = WorkoutHistoryEntry(today.timeInMillis + 60 * 60 * 1000L, 30, "Cardio")
        val otherDay = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }.timeInMillis
        val history = listOf(first, WorkoutHistoryEntry(otherDay, 20, "Siła"), second)

        assertEquals(listOf(first, second), historyForDay(history, historyDayStart(today.timeInMillis)))
    }

    @Test
    fun selectedDayHighlightReplacesTodayHighlight() {
        val today = 100L
        val selected = 200L
        assertTrue(isHighlightedHistoryDay(today, null, today))
        assertFalse(isHighlightedHistoryDay(today, selected, today))
        assertTrue(isHighlightedHistoryDay(selected, selected, today))
    }

    @Test
    fun unitPreferenceChangesInstructionsForNewPlans() {
        assertEquals("kg, km, cm", workoutUnitExamples(true))
        assertEquals("lb, mi, ft/in", workoutUnitExamples(false))
        assertTrue(workoutUnitInstruction(true).contains("startowe w kg"))
        assertTrue(workoutUnitInstruction(false).contains("startowe w lb"))
    }
}
