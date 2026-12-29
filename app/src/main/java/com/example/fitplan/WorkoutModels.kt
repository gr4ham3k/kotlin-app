package com.example.fitplan

internal data class Exercise(val name: String, val detail: String, val sets: Int, val reps: String, val rest: Int, val description: String)
internal data class Plan(val title: String, val goal: String, val level: String, val minutes: Int, val prompt: String, val exercises: List<Exercise>)
internal data class WorkoutHistoryEntry(
    val completedAt: Long,
    val durationMinutes: Int,
    val planTitle: String,
    val plan: Plan? = null,
)
internal data class WorkoutSession(
    val exerciseIndex: Int,
    val completedSets: Set<Int>,
    val timerSeconds: Int,
    val elapsedMillis: Long,
)
internal enum class Page { HOME, PLAN, WORKOUT, PLANS, STATS, SETTINGS, HISTORY_DETAIL }

internal fun exerciseCountLabel(count: Int): String = when (count) {
    1 -> "1 ćwiczenie"
    in 2..4 -> "$count ćwiczenia"
    else -> "$count ćwiczeń"
}

internal fun setCountLabel(count: Int): String = if (count == 1) "1 seria" else "$count serie"

internal fun emptyPlan() = Plan("Brak wygenerowanego planu", "", "", 0, "", emptyList())

