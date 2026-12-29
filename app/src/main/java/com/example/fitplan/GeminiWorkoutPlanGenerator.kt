package com.example.fitplan

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import org.json.JSONObject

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
            maxOutputTokens = 900
        },
    )

    suspend fun generate(description: String, units: String): Plan {
        val prompt = """
            Ułóż bezpieczny, praktyczny plan treningowy w języku polskim.
            Zwróć wyłącznie JSON zgodny z podanym schematem.
            Opis użytkownika: "$description".
            Dobierz cel, poziom i czas na podstawie opisu. Jeśli czas nie został podany, przyjmij 30 minut.
            Przy wartościach wagi, odległości i wzrostu używaj systemu jednostek: $units.
            Wygeneruj dokładnie 4 ćwiczenia dobrane do celu, poziomu, czasu i sprzętu z opisu.
            Dla każdego ćwiczenia podaj krótkie podsumowanie (maks. 10 słów), instrukcję techniczną (maks. 20 słów), 1–4 serie,
            powtórzenia albo czas trwania oraz odpoczynek 15–180 sekund.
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
        return parsePlan(text, description)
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

    private fun parsePlan(raw: String, prompt: String): Plan {
        val json = JSONObject(raw)
        val exercisesJson = json.getJSONArray("exercises")
        require(exercisesJson.length() == 4) { "AI zwróciło nieprawidłową liczbę ćwiczeń." }

        val exercises = (0 until exercisesJson.length()).map { index ->
            val item = exercisesJson.getJSONObject(index)
            val name = item.getString("name").trim()
            val detail = item.getString("summary").trim()
            val reps = item.getString("reps").trim()
            val instructions = item.getString("instructions").trim()
            val sets = item.getInt("sets")
            val rest = item.getInt("restSeconds")
            require(name.isNotBlank() && detail.isNotBlank() && reps.isNotBlank() && instructions.isNotBlank()) {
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
            )
        }

        return Plan(
            title = json.getString("title").take(80),
            goal = json.optString("goal").ifBlank { "Cel dopasowany do opisu" }.take(60),
            level = json.optString("level").ifBlank { "Dopasowany do opisu" }.take(60),
            minutes = json.optInt("minutes", 30).coerceIn(10, 120),
            prompt = prompt,
            exercises = exercises,
        )
    }
}
