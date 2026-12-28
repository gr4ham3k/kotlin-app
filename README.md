# FitPlan

FitPlan is a Polish Android workout-planning app built with Kotlin and Jetpack Compose. The workout planner uses Gemini through Firebase AI Logic and follows the supplied interface exports and the functional scope in `../praca.pdf`.

## Features

- Describe a workout and choose a goal, training level, and duration.
- Generate a tailored workout plan with Gemini, including sets, reps, exercise tips, and rest durations.
- Save the current plan in **Moje plany**.
- Run a guided workout, mark sets complete, and use a rest countdown timer.
- Save finished workouts locally and view activity history and basic statistics.

## Run

Open this directory in Android Studio and run the `app` configuration on an Android 8.0 (API 26) or newer device or emulator. The project uses the Gradle wrapper. Gemini requests require the one-time Firebase setup below.

## Connect Gemini

1. Create a Firebase project in the [Firebase Console](https://console.firebase.google.com/) and register an Android app with package name `com.example.fitplan`.
2. In **AI Services → AI Logic**, choose **Get started** and select **Gemini Developer API**. It currently offers a no-cost getting-started path; quotas and terms can change.
3. Download that Android app's `google-services.json` and place it at `app/google-services.json`. This file is intentionally ignored by Git.
4. Run the debug app. Firebase App Check's debug provider prints a debug token in Android Studio Logcat. Register that token in Firebase Console under **App Check → Apps → Manage debug tokens**. Keep the token private and out of Git.
5. Run **Generuj plan z AI**. The app sends the description, goal, level, and duration to Gemini through Firebase AI Logic. Gemini returns structured JSON; the app validates the exercise count, set count, and rest durations before showing the plan.

Firebase AI Logic keeps the Gemini Developer API key off the Android client and uses App Check to protect requests. For model details and current setup instructions, see the [Firebase AI Logic Android guide](https://firebase.google.com/docs/ai-logic/get-started?platform=android) and [model list](https://firebase.google.com/docs/ai-logic/models).

## Data

Plan preferences and workout history are stored in the app's private `SharedPreferences` storage. The current workout description is saved locally so it can be restored when the app is reopened. When generating a plan, the description and selected training parameters are also sent to Google's Gemini service for processing.

Workout history records a completion when the user reaches the final exercise and taps **Zakończ trening**. The prototype uses one active generated plan and a small set of built-in exercise templates.

## Main implementation

- `app/src/main/java/com/example/fitplan/MainActivity.kt` — Compose screens, navigation, loading/error states, timer, and local history persistence.
- `app/src/main/java/com/example/fitplan/GeminiWorkoutPlanGenerator.kt` — Gemini request, structured response schema, and response validation.
- `app/src/main/java/com/example/fitplan/ui/theme/` — app theme.

## Project scope notes

The interface includes the home planner, generated plan, active workout, saved plans/history, and statistics. AI generation needs a Firebase project configuration and a registered App Check debug token before it can call Gemini.
