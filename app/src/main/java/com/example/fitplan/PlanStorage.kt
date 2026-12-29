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

internal fun currentWeekBounds(now: Long = System.currentTimeMillis()): Pair<Long, Long> {
    val start = Calendar.getInstance().apply {
        timeInMillis = now
        firstDayOfWeek = Calendar.MONDAY
        set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val end = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, 7) }
    return start.timeInMillis to end.timeInMillis
}

internal class WorkoutPlanRepository(private val preferences: android.content.SharedPreferences) {
    fun readPlan(): Plan? = try {
        val json = preferences.getString("currentPlan", null)?.let(::JSONObject) ?: return null
        val array = json.getJSONArray("exercises")
        val exercises = (0 until array.length()).map { index ->
            val item = array.getJSONObject(index)
            Exercise(item.getString("name"), item.getString("detail"), item.getInt("sets"), item.getString("reps"), item.getInt("rest"), item.getString("description"))
        }
        Plan(json.getString("title"), json.getString("goal"), json.getString("level"), json.getInt("minutes"), json.getString("prompt"), exercises)
    } catch (_: Exception) { null }

    fun savePlan(plan: Plan) {
        val exercises = JSONArray()
        plan.exercises.forEach { exercises.put(JSONObject().put("name", it.name).put("detail", it.detail).put("sets", it.sets).put("reps", it.reps).put("rest", it.rest).put("description", it.description)) }
        val json = JSONObject().put("title", plan.title).put("goal", plan.goal).put("level", plan.level).put("minutes", plan.minutes).put("prompt", plan.prompt).put("exercises", exercises)
        preferences.edit().putString("currentPlan", json.toString()).apply()
    }

    fun readHistory(): List<WorkoutHistoryEntry> = try {
        val array = JSONArray(preferences.getString("history", "[]") ?: "[]")
        (0 until array.length()).mapNotNull { index ->
            val value = array.get(index)
            when (value) {
                is JSONObject -> WorkoutHistoryEntry(value.getLong("completedAt"), value.getInt("durationMinutes"), value.optString("planTitle", "Trening"))
                is Number -> WorkoutHistoryEntry(value.toLong(), 0, "Trening")
                else -> null
            }
        }
    } catch (_: Exception) { emptyList() }

    fun saveHistory(history: List<WorkoutHistoryEntry>) {
        val array = JSONArray()
        history.forEach { array.put(JSONObject().put("completedAt", it.completedAt).put("durationMinutes", it.durationMinutes).put("planTitle", it.planTitle)) }
        preferences.edit().putString("history", array.toString()).apply()
    }

    fun readWorkoutSession(): WorkoutSession? = try {
        val json = preferences.getString("activeWorkout", null)?.let(::JSONObject) ?: return null
        val setsJson = json.getJSONArray("completedSets")
        WorkoutSession(
            exerciseIndex = json.getInt("exerciseIndex").coerceAtLeast(0),
            completedSets = (0 until setsJson.length()).map { setsJson.getInt(it) }.toSet(),
            timerSeconds = json.getInt("timerSeconds").coerceAtLeast(0),
            elapsedMillis = if (json.has("elapsedMillis")) {
                json.getLong("elapsedMillis").coerceAtLeast(0L)
            } else {
                (System.currentTimeMillis() - json.optLong("workoutStartedAt", System.currentTimeMillis())).coerceAtLeast(0L)
            },
        )
    } catch (_: Exception) { null }

    fun saveWorkoutSession(session: WorkoutSession) {
        val sets = JSONArray()
        session.completedSets.sorted().forEach(sets::put)
        val json = JSONObject()
            .put("exerciseIndex", session.exerciseIndex)
            .put("completedSets", sets)
            .put("timerSeconds", session.timerSeconds)
            .put("elapsedMillis", session.elapsedMillis.coerceAtLeast(0L))
        preferences.edit().putString("activeWorkout", json.toString()).apply()
    }

    fun clearWorkoutSession() {
        preferences.edit().remove("activeWorkout").apply()
    }
}
