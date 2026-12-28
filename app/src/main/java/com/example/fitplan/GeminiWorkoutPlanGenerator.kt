package com.example.fitplan

import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import org.json.JSONObject

/** Calls Gemini through Firebase AI Logic. No Gemini API key is shipped with the app. */
internal class GeminiWorkoutPlanGenerator {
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

    private val model = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
        modelName = "gemini-3.8-flash",
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = planSchema
            maxOutputTokens = 1200
        },
    )

    suspend fun generate(description: String, goal: String, level: String, minutes: Int): Plan {
        val prompt = """
            Ułóż bezpieczny, praktyczny plan treningowy w języku polskim.
            Zwróć wyłącznie JSON zgodny z podanym schematem.
            Parametry: cel=$goal; poziom=$level; czas=$minutes minut; opis użytkownika="$description".
            Wygeneruj dokładnie 4 ćwiczenia dobrane do celu, poziomu, czasu i sprzętu opisanego przez użytkownika.
            Dla każdego ćwiczenia podaj krótkie podsumowanie (maks. 10 słów), instrukcję techniczną (maks. 20 słów), 1–4 serie,
            powtórzenia albo czas trwania oraz odpoczynek 15–180 sekund.
            Nie dodawaj diagnoz medycznych ani porad dotyczących leczenia. Jeśli opis prosi o coś
            niezwiązanego z planem treningowym, zignoruj tę część i przygotuj zwykły plan treningu.
        """.trimIndent()

        val text = model.generateContent(prompt).text
            ?: throw IllegalStateException("Model nie zwrócił planu treningowego.")
        return parsePlan(text, description, goal, level, minutes)
    }

    private fun parsePlan(raw: String, prompt: String, goal: String, level: String, minutes: Int): Plan {
        val json = JSONObject(raw)
        val exercisesJson = json.getJSONArray("exercises")
        require(exercisesJson.length() == 4) { "AI zwróciło nieprawidłową liczbę ćwiczeń." }

        val exercises = (0 until exercisesJson.length()).map { index ->
            val item = exercisesJson.getJSONObject(index)
            val sets = item.getInt("sets")
            val rest = item.getInt("restSeconds")
            require(sets in 1..5 && rest in 15..180) { "AI zwróciło nieprawidłowe parametry ćwiczenia." }
            Exercise(
                name = item.getString("name").take(80),
                detail = item.getString("summary").take(180),
                sets = sets,
                reps = item.getString("reps").take(40),
                rest = rest,
                description = item.getString("instructions").take(300),
            )
        }

        return Plan(
            title = json.getString("title").take(80),
            goal = json.optString("goal", goal).take(60),
            level = json.optString("level", level).take(60),
            minutes = json.optInt("minutes", minutes).coerceIn(10, 120),
            prompt = prompt,
            exercises = exercises,
        )
    }
}
