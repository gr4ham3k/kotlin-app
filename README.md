# FitPlan

FitPlan is a Polish Android workout-planning prototype built with Kotlin and Jetpack Compose. It follows the supplied interface exports and the functional scope in `../praca.pdf`.

## Features

- Describe a workout and choose a goal, training level, and duration.
- Generate a tailored sample workout plan with sets, reps, exercise tips, and rest durations.
- Save the current plan in **Moje plany**.
- Run a guided workout, mark sets complete, and use a rest countdown timer.
- Save finished workouts locally and view activity history and basic statistics.

## Run

Open this directory in Android Studio and run the `app` configuration on an Android 8.0 (API 26) or newer device or emulator. The app uses the project's Gradle wrapper and does not need a backend to demonstrate its current flows.

## Data and planner

Plan preferences and workout history are stored in the app's private `SharedPreferences` storage. The planner is currently an offline, rule-based prototype: it selects an exercise template based on the entered description and selected options. It does **not** call an AI service. Connecting a real AI provider requires a backend/API decision and credentials; secrets should not be embedded in the Android app.

Workout history records a completion when the user reaches the final exercise and taps **Zakończ trening**. The prototype uses one active generated plan and a small set of built-in exercise templates.

## Main implementation

- `app/src/main/java/com/example/fitplan/MainActivity.kt` — Compose screens, navigation, sample planner, timer, and local history persistence.
- `app/src/main/java/com/example/fitplan/ui/theme/` — app theme.

## Project scope notes

The interface includes the home planner, generated plan, active workout, saved plans/history, and statistics. The original paper describes AI-generated plans; the current local prototype keeps that interaction available without representing the sample generator as a connected AI model.
