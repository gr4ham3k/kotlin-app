package com.example.fitplan

import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

internal fun todayLabel(): String = SimpleDateFormat("EEEE, d MMMM", Locale.forLanguageTag("pl-PL")).format(Date()).replaceFirstChar { it.uppercase() }
internal fun formatMinutes(minutes: Int): String = when { minutes <= 0 -> "czas nieznany"; minutes < 60 -> "$minutes min"; else -> "${minutes / 60} h ${minutes % 60} min" }
internal fun formatHours(minutes: Int): String = String.format(Locale.forLanguageTag("pl-PL"), "%.1f h", minutes / 60.0)

internal fun weekStartFor(timestamp: Long): Long = Calendar.getInstance().apply {
    timeInMillis = timestamp
    firstDayOfWeek = Calendar.MONDAY
    set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

internal fun weekBoundsFor(weekStart: Long): Pair<Long, Long> {
    val start = weekStartFor(weekStart)
    val end = Calendar.getInstance().apply { timeInMillis = start; add(Calendar.DAY_OF_MONTH, 7) }
    return start to end.timeInMillis
}

internal fun currentWeekBounds(now: Long = System.currentTimeMillis()): Pair<Long, Long> = weekBoundsFor(weekStartFor(now))

internal fun shiftWeekStart(weekStart: Long, numberOfWeeks: Int): Long = Calendar.getInstance().apply {
    timeInMillis = weekStartFor(weekStart)
    add(Calendar.DAY_OF_MONTH, numberOfWeeks * 7)
}.timeInMillis

internal fun dailyWorkoutCounts(history: List<WorkoutHistoryEntry>, weekStart: Long): List<Int> = (0..6).map { dayIndex ->
    val dayStart = Calendar.getInstance().apply { timeInMillis = weekStart; add(Calendar.DAY_OF_MONTH, dayIndex) }.timeInMillis
    val dayEnd = Calendar.getInstance().apply { timeInMillis = weekStart; add(Calendar.DAY_OF_MONTH, dayIndex + 1) }.timeInMillis
    history.count { it.completedAt in dayStart until dayEnd }
}

internal fun weekRangeLabel(weekStart: Long): String {
    val startCalendar = Calendar.getInstance().apply { timeInMillis = weekStartFor(weekStart) }
    val start = startCalendar.time
    val endCalendar = (startCalendar.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 6) }
    val end = endCalendar.time
    val locale = Locale.forLanguageTag("pl-PL")
    val sameMonth = startCalendar.get(Calendar.MONTH) == endCalendar.get(Calendar.MONTH) &&
        startCalendar.get(Calendar.YEAR) == endCalendar.get(Calendar.YEAR)
    val sameYear = startCalendar.get(Calendar.YEAR) == endCalendar.get(Calendar.YEAR)
    return when {
        sameMonth -> "${SimpleDateFormat("d", locale).format(start)}–${SimpleDateFormat("d MMM yyyy", locale).format(end)}"
        sameYear -> "${SimpleDateFormat("d MMM", locale).format(start)}–${SimpleDateFormat("d MMM yyyy", locale).format(end)}"
        else -> "${SimpleDateFormat("d MMM yyyy", locale).format(start)}–${SimpleDateFormat("d MMM yyyy", locale).format(end)}"
    }
}

internal fun historyDayStart(timestamp: Long): Long = Calendar.getInstance().apply {
    timeInMillis = timestamp
    set(Calendar.HOUR_OF_DAY, 0)
    set(Calendar.MINUTE, 0)
    set(Calendar.SECOND, 0)
    set(Calendar.MILLISECOND, 0)
}.timeInMillis

internal fun historyForDay(history: List<WorkoutHistoryEntry>, dayStart: Long): List<WorkoutHistoryEntry> =
    history.filter { historyDayStart(it.completedAt) == dayStart }

internal fun isHighlightedHistoryDay(dayStart: Long, selectedDayStart: Long?, todayStart: Long): Boolean =
    selectedDayStart?.let { it == dayStart } ?: (dayStart == todayStart)

internal fun groupHistoryByDay(history: List<WorkoutHistoryEntry>): List<Pair<Long, List<WorkoutHistoryEntry>>> =
    history.sortedByDescending { it.completedAt }
        .groupBy { historyDayStart(it.completedAt) }
        .toSortedMap(reverseOrder())
        .toList()

internal fun historyDayLabel(dayStart: Long, now: Long = System.currentTimeMillis()): String {
    val todayStart = historyDayStart(now)
    val yesterdayStart = Calendar.getInstance().apply {
        timeInMillis = todayStart
        add(Calendar.DAY_OF_YEAR, -1)
    }.timeInMillis
    val locale = Locale.forLanguageTag("pl-PL")
    val date = SimpleDateFormat("d MMMM", locale).format(Date(dayStart))
    val weekday = SimpleDateFormat("EEEE", locale).format(Date(dayStart)).replaceFirstChar { it.uppercase(locale) }
    return when (dayStart) {
        todayStart -> "Dzisiaj, $date"
        yesterdayStart -> "Wczoraj, $date"
        else -> "$weekday, $date ${SimpleDateFormat("yyyy", locale).format(Date(dayStart))}"
    }
}

internal class WorkoutPlanRepository(private val preferences: android.content.SharedPreferences) {
    fun readPlan(): Plan? = try {
        val json = preferences.getString("currentPlan", null)?.let(::JSONObject) ?: return null
        parsePlan(json)
    } catch (_: Exception) { null }

    fun savePlan(plan: Plan) {
        preferences.edit().putString("currentPlan", plan.toJson().toString()).apply()
    }

    fun readHistory(): List<WorkoutHistoryEntry> = try {
        val array = JSONArray(preferences.getString("history", "[]") ?: "[]")
        (0 until array.length()).mapNotNull { index ->
            val value = array.get(index)
            when (value) {
                is JSONObject -> WorkoutHistoryEntry(
                    completedAt = value.getLong("completedAt"),
                    durationMinutes = value.getInt("durationMinutes"),
                    planTitle = value.optString("planTitle", "Trening"),
                    plan = value.optJSONObject("plan")?.let { planJson -> runCatching { parsePlan(planJson) }.getOrNull() },
                )
                is Number -> WorkoutHistoryEntry(value.toLong(), 0, "Trening")
                else -> null
            }
        }
    } catch (_: Exception) { emptyList() }

    fun saveHistory(history: List<WorkoutHistoryEntry>) {
        val array = JSONArray()
        history.forEach { entry ->
            val json = JSONObject()
                .put("completedAt", entry.completedAt)
                .put("durationMinutes", entry.durationMinutes)
                .put("planTitle", entry.planTitle)
            entry.plan?.let { json.put("plan", it.toJson()) }
            array.put(json)
        }
        preferences.edit().putString("history", array.toString()).apply()
    }

    private fun parsePlan(json: JSONObject): Plan {
        val exercises = json.getJSONArray("exercises").let { array ->
            (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                Exercise(
                    item.getString("name"), item.getString("detail"), item.getInt("sets"),
                    item.getString("reps"), item.getInt("rest"), item.getString("description"),
                    load = item.optString("load").takeIf { item.has("load") && it.isNotBlank() },
                )
            }
        }
        return Plan(
            json.getString("title"), json.getString("goal"), json.getString("level"),
            json.getInt("minutes"), json.getString("prompt"), exercises,
            metricUnits = if (json.has("metricUnits") && !json.isNull("metricUnits")) json.optBoolean("metricUnits") else null,
        )
    }

    private fun Plan.toJson(): JSONObject {
        val exercises = JSONArray()
        this.exercises.forEach { exercise ->
            exercises.put(
                JSONObject()
                    .put("name", exercise.name)
                    .put("detail", exercise.detail)
                    .put("sets", exercise.sets)
                    .put("reps", exercise.reps)
                    .put("rest", exercise.rest)
                    .put("description", exercise.description)
                    .apply { exercise.load?.let { put("load", it) } }
            )
        }
        return JSONObject()
            .put("title", title)
            .put("goal", goal)
            .put("level", level)
            .put("minutes", minutes)
            .put("prompt", prompt)
            .put("exercises", exercises)
            .apply { metricUnits?.let { put("metricUnits", it) } }
    }

    fun readWorkoutSession(): WorkoutSession? = try {
        val json = preferences.getString("activeWorkout", null)?.let(::JSONObject) ?: return null
        val setsJson = json.getJSONArray("completedSets")
        val exerciseIndex = json.getInt("exerciseIndex").coerceAtLeast(0)
        val completedSets = (0 until setsJson.length()).map { setsJson.getInt(it) }.toSet()
        val completedSetsByExercise = json.optJSONObject("completedSetsByExercise")?.let { values ->
            buildMap {
                val keys = values.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val index = key.toIntOrNull() ?: continue
                    val setArray = values.optJSONArray(key) ?: continue
                    put(index, (0 until setArray.length()).map { setArray.getInt(it) }.toSet())
                }
            }
        }.orEmpty() + (exerciseIndex to completedSets)
        val timerSeconds = json.getInt("timerSeconds").coerceAtLeast(0)
        val timerSecondsByExercise = json.optJSONObject("timerSecondsByExercise")?.let { values ->
            buildMap {
                val keys = values.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val index = key.toIntOrNull() ?: continue
                    put(index, values.optInt(key).coerceAtLeast(0))
                }
            }
        }.orEmpty() + (exerciseIndex to timerSeconds)
        WorkoutSession(
            exerciseIndex = exerciseIndex,
            completedSets = completedSets,
            timerSeconds = timerSeconds,
            elapsedMillis = if (json.has("elapsedMillis")) {
                json.getLong("elapsedMillis").coerceAtLeast(0L)
            } else {
                (System.currentTimeMillis() - json.optLong("workoutStartedAt", System.currentTimeMillis())).coerceAtLeast(0L)
            },
            completedSetsByExercise = completedSetsByExercise,
            timerSecondsByExercise = timerSecondsByExercise,
        )
    } catch (_: Exception) { null }

    fun saveWorkoutSession(session: WorkoutSession) {
        val sets = JSONArray()
        session.completedSets.sorted().forEach(sets::put)
        val allSets = JSONObject()
        session.completedSetsByExercise.forEach { (index, values) ->
            allSets.put(index.toString(), JSONArray().also { array -> values.sorted().forEach(array::put) })
        }
        val allTimers = JSONObject()
        session.timerSecondsByExercise.forEach { (index, seconds) -> allTimers.put(index.toString(), seconds.coerceAtLeast(0)) }
        val json = JSONObject()
            .put("exerciseIndex", session.exerciseIndex)
            .put("completedSets", sets)
            .put("timerSeconds", session.timerSeconds)
            .put("completedSetsByExercise", allSets)
            .put("timerSecondsByExercise", allTimers)
            .put("elapsedMillis", session.elapsedMillis.coerceAtLeast(0L))
        preferences.edit().putString("activeWorkout", json.toString()).apply()
    }

    fun clearWorkoutSession() {
        preferences.edit().remove("activeWorkout").apply()
    }
}
