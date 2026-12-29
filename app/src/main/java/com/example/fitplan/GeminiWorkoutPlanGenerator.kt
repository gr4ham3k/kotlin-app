package com.example.fitplan

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import org.json.JSONObject
import java.util.Locale

private val exerciseCountPattern = Regex(
    """(?iu)(\d{1,2}|jeden|jedna|jedno|jedną|dwa|dwie|trzy|cztery|pięć|piec|sześć|szesc|siedem|osiem|dziewięć|dziewiec|dziesięć|dziesiec)\s+(?:ćwiczenie|ćwiczenia|ćwiczeń|exercises?)(?![\p{L}])"""
)

internal fun requestedExerciseCount(description: String): Int? {
    val numberWords = mapOf(
        "jeden" to 1, "jedna" to 1, "jedno" to 1, "jedną" to 1,
        "dwa" to 2, "dwie" to 2, "trzy" to 3, "cztery" to 4,
        "pięć" to 5, "piec" to 5, "sześć" to 6, "szesc" to 6,
        "siedem" to 7, "osiem" to 8, "dziewięć" to 9, "dziewiec" to 9,
        "dziesięć" to 10, "dziesiec" to 10,
    )
    val token = exerciseCountPattern.findAll(description).lastOrNull()?.groupValues?.get(1) ?: return null
    val count = token.lowercase(Locale.ROOT).toIntOrNull() ?: numberWords[token.lowercase(Locale.ROOT)] ?: return null
    return count.takeIf { it in 1..10 }
}

/** Calls Gemini through Firebase AI Logic. No Gemini API key is shipped with the app. */
internal class GeminiWorkoutPlanGenerator {
    private val backend = Firebase.ai(backend = GenerativeBackend.googleAI())
    private val planSchema = Schema.obj(
        mapOf(
            "title" to Schema.string(),
            "goal" to Schema.string(),
            "level" to Schema.string(),
            "minutes" to Schema.integer(),
            "exercises" to Schema.array(
                Schema.obj(
                    mapOf(
                        "name" to Schema.string(),
                        "summary" to Schema.string(),
                        "sets" to Schema.integer(),
                        "reps" to Schema.string(),
                        "load" to Schema.string(),
                        "restSeconds" to Schema.integer(),
                        "instructions" to Schema.string(),
                    )
                )
            ),
        )
    )

    private val primaryModel = createModel("gemini-3.5-flash-lite")
    private val fallbackModel = createModel("gemini-3.8-flash")

    private fun createModel(name: String) = backend.generativeModel(
        modelName = name,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = planSchema
            maxOutputTokens = 1200
        },
    )

    suspend fun generate(description: String, metric: Boolean): Plan {
        val requestedCount = requestedExerciseCount(description)
        val countInstruction = if (requestedCount != null) {
            "Użytkownik prosi o dokładnie $requestedCount ćwiczeń. Zwróć dokładnie $requestedCount obiektów w tablicy exercises."
        } else {
            "Jeśli użytkownik nie podał liczby ćwiczeń, dobierz ją do czasu: 2–3 dla treningu do 15 minut, 3–4 dla 16–30 minut, więcej dla dłuższych treningów (maksymalnie 10)."
        }
        val prompt = """
            Ułóż bezpieczny, praktyczny plan treningowy w języku polskim.
            Zwróć wyłącznie JSON zgodny z podanym schematem.
            Opis użytkownika: "$description".
            Dobierz cel, poziom i czas na podstawie opisu. Jeśli czas nie został podany, przyjmij 30 minut.
            ${workoutUnitInstruction(metric)}
            $countInstruction Dobierz ćwiczenia do celu, czasu i sprzętu z opisu.
            Dla każdego ćwiczenia zwróć pole load z proponowanym obciążeniem startowym albo informacją „Masa ciała” / „Bez dodatkowego obciążenia”.
            W instrukcji technicznej zaznacz, że obciążenie jest orientacyjne i należy je zmniejszyć, jeśli utrudnia poprawną technikę.
            Podaj krótkie podsumowanie (maks. 10 słów), instrukcję techniczną (maks. 20 słów), 1–4 serie,
            powtórzenia albo czas trwania oraz odpoczynek 15–180 sekund.
            Upewnij się, że łączny czas planu jest możliwy do wykonania w podanym czasie.
            Nie dodawaj diagnoz medycznych ani porad dotyczących leczenia. Jeśli opis prosi o coś
            niezwiązanego z planem treningowym, zignoruj tę część i przygotuj zwykły plan treningu.
        """.trimIndent()

        val response = try {
            primaryModel.generateContent(prompt)
        } catch (error: Exception) {
            if (!error.isTransientModelError()) throw error
            try {
                fallbackModel.generateContent(prompt)
            } catch (fallbackError: Exception) {
                if (!fallbackError.isTransientModelError()) throw fallbackError
                throw IllegalStateException(
                    "Gemini nie zdążyło odpowiedzieć albo jest przeciążone. Spróbuj ponownie za chwilę.",
                    fallbackError,
                )
            }
        }
        val text = response.text
            ?: throw IllegalStateException("Model nie zwrócił planu treningowego.")
        return parsePlan(text, description, requestedCount, metric)
    }

    private fun Exception.isTransientModelError(): Boolean {
        var current: Throwable? = this
        while (current != null) {
            val message = current.message.orEmpty().lowercase()
            if ("overload" in message || "resource exhausted" in message || "resource_exhausted" in message ||
                "service unavailable" in message || "http 429" in message || "http 503" in message ||
                "code: 429" in message || "code: 503" in message || "deadline" in message ||
                "timeout" in message || "timed out" in message
            ) return true
            current = current.cause
        }
        return false
    }

    private fun parsePlan(raw: String, prompt: String, requestedCount: Int?, metric: Boolean): Plan {
        val json = JSONObject(raw)
        val exercisesJson = json.getJSONArray("exercises")
        require(exercisesJson.length() in 1..10) { "AI zwróciło nieprawidłową liczbę ćwiczeń." }
        require(requestedCount == null || exercisesJson.length() == requestedCount) {
            "AI nie zastosowało podanej liczby ćwiczeń. Spróbuj wygenerować plan ponownie."
        }

        val exercises = (0 until exercisesJson.length()).map { index ->
            val item = exercisesJson.getJSONObject(index)
            val name = item.getString("name").trim()
            val detail = item.getString("summary").trim()
            val reps = item.getString("reps").trim()
            val load = item.getString("load").trim()
            val instructions = item.getString("instructions").trim()
            val sets = item.getInt("sets")
            val rest = item.getInt("restSeconds")
            require(name.isNotBlank() && detail.isNotBlank() && reps.isNotBlank() && load.isNotBlank() && instructions.isNotBlank()) {
                "AI zwróciło puste dane ćwiczenia. Spróbuj ponownie."
            }
            require(sets in 1..4 && rest in 15..180) { "AI zwróciło nieprawidłowe parametry ćwiczenia." }
            Exercise(
                name = name.take(80),
                detail = detail.take(180),
                sets = sets,
                reps = reps.take(40),
                rest = rest,
                description = instructions.take(300),
                load = load.take(60),
            )
        }

        return Plan(
            title = json.getString("title").take(80),
            goal = json.optString("goal").ifBlank { "Cel dopasowany do opisu" }.take(60),
            level = json.optString("level").ifBlank { "Dopasowany do opisu" }.take(60),
            minutes = json.optInt("minutes", 30).coerceIn(10, 120),
            prompt = prompt,
            exercises = exercises,
            metricUnits = metric,
        )
    }
}
