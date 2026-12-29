package com.example.fitplan

internal data class Exercise(
    val name: String,
    val detail: String,
    val sets: Int,
    val reps: String,
    val rest: Int,
    val description: String,
    val load: String? = null,
)
internal data class Plan(
    val title: String,
    val goal: String,
    val level: String,
    val minutes: Int,
    val prompt: String,
    val exercises: List<Exercise>,
    val metricUnits: Boolean? = null,
)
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
    val completedSetsByExercise: Map<Int, Set<Int>> = mapOf(exerciseIndex to completedSets),
    val timerSecondsByExercise: Map<Int, Int> = mapOf(exerciseIndex to timerSeconds),
)
internal enum class Page { HOME, PLAN, WORKOUT, PLANS, STATS, SETTINGS, HISTORY_DETAIL }

internal fun exerciseCountLabel(count: Int): String = when (count) {
    1 -> "1 ćwiczenie"
    in 2..4 -> "$count ćwiczenia"
    else -> "$count ćwiczeń"
}

internal fun setCountLabel(count: Int): String = if (count == 1) "1 seria" else "$count serie"

internal fun workoutUnitExamples(metric: Boolean): String = if (metric) "kg, km, cm" else "lb, mi, ft/in"

internal fun workoutUnitInstruction(metric: Boolean): String = if (metric) {
    "Używaj jednostek metrycznych: obciążenie w kg, dystans w km (krótkie odcinki w m), wzrost w cm. " +
        "Dla ćwiczeń z ciężarem podaj konkretne, ostrożne obciążenie startowe w kg; dla hantli podaj wagę jednej hantli, a dla sztangi łączną wagę. " +
        "Jeśli brakuje informacji o doświadczeniu, przyjmij poziom początkujący. Dla ćwiczeń bez ciężaru wpisz „Masa ciała” albo „Bez dodatkowego obciążenia”. " +
        "Jeśli użytkownik podał wartości w jednostkach imperialnych, przelicz je na metryczne. Nie dodawaj ciężaru do ćwiczeń, które go nie wymagają."
} else {
    "Używaj jednostek imperialnych: obciążenie w lb, dystans w mi (krótkie odcinki w ft), wzrost w ft/in. " +
        "Dla ćwiczeń z ciężarem podaj konkretne, ostrożne obciążenie startowe w lb; dla hantli podaj wagę jednej hantli, a dla sztangi łączną wagę. " +
        "Jeśli brakuje informacji o doświadczeniu, przyjmij poziom początkujący. Dla ćwiczeń bez ciężaru wpisz „Masa ciała” albo „Bez dodatkowego obciążenia”. " +
        "Jeśli użytkownik podał wartości w jednostkach metrycznych, przelicz je na imperialne. Nie dodawaj ciężaru do ćwiczeń, które go nie wymagają."
}

internal fun emptyPlan() = Plan("Brak wygenerowanego planu", "", "", 0, "", emptyList())

