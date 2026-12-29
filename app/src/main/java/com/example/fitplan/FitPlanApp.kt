package com.example.fitplan

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val Night = Color(0xFF100F15)
private val SurfaceNight = Color(0xFF1B1922)
private val SurfaceRaised = Color(0xFF24212D)
private val Lavender = Color(0xFFC9A7FF)
private val LavenderBright = Color(0xFFB88CFF)
private val OnNight = Color(0xFFF4F0FA)
private val MutedNight = Color(0xFFA9A3B2)
private val BorderNight = Color(0xFF34303D)

@Composable
internal fun FitPlanApp(prefs: android.content.SharedPreferences) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val generator = remember { GeminiWorkoutPlanGenerator() }
    val planRepository = remember { WorkoutPlanRepository(prefs) }
    var page by remember { mutableStateOf(Page.HOME) }
    var prompt by remember { mutableStateOf(prefs.getString("prompt", "") ?: "") }
    val restoredPlan = remember { planRepository.readPlan() }
    val restoredSession = remember { planRepository.readWorkoutSession() }
    val canRestoreSession = restoredPlan != null && restoredSession != null &&
        restoredSession.exerciseIndex in restoredPlan.exercises.indices
    var plan by remember { mutableStateOf(restoredPlan ?: emptyPlan()) }
    var hasPlan by remember { mutableStateOf(restoredPlan != null) }
    var saved by remember { mutableStateOf(prefs.getBoolean("saved", false) && restoredPlan != null) }
    var history by remember { mutableStateOf(planRepository.readHistory()) }
    var selectedWeekStart by remember { mutableLongStateOf(currentWeekBounds().first) }
    var selectedHistoryEntry by remember { mutableStateOf<WorkoutHistoryEntry?>(null) }
    var historyDetailOrigin by remember { mutableStateOf(Page.PLANS) }
    var darkTheme by remember { mutableStateOf(prefs.getBoolean("darkTheme", true)) }
    var metric by remember { mutableStateOf(prefs.getBoolean("metric", true)) }
    var exerciseIndex by remember { mutableIntStateOf(if (canRestoreSession) restoredSession!!.exerciseIndex else 0) }
    var completedSets by remember {
        mutableStateOf(
            if (canRestoreSession) {
                restoredSession!!.completedSets.intersect(1..restoredPlan!!.exercises[restoredSession.exerciseIndex].sets)
            } else emptySet()
        )
    }
    var completedSetsByExercise by remember {
        mutableStateOf(if (canRestoreSession) restoredSession!!.completedSetsByExercise else emptyMap())
    }
    var timerSeconds by remember { mutableIntStateOf(if (canRestoreSession) restoredSession!!.timerSeconds else 0) }
    var timerSecondsByExercise by remember {
        mutableStateOf(if (canRestoreSession) restoredSession!!.timerSecondsByExercise else emptyMap())
    }
    var timerRunning by remember { mutableStateOf(false) }
    var elapsedBeforeCurrentSegment by remember { mutableLongStateOf(if (canRestoreSession) restoredSession!!.elapsedMillis else 0L) }
    var workoutSegmentStartedAt by remember { mutableLongStateOf(0L) }
    var hasActiveSession by remember { mutableStateOf(canRestoreSession) }
    var generating by remember { mutableStateOf(false) }
    var generationError by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf("") }

    val openHistoryEntry: (WorkoutHistoryEntry) -> Unit = { entry ->
        selectedHistoryEntry = entry
        historyDetailOrigin = page
        page = Page.HISTORY_DETAIL
    }
    val changeSelectedWeek: (Int) -> Unit = { offset ->
        selectedWeekStart = shiftWeekStart(selectedWeekStart, offset).coerceAtMost(currentWeekBounds().first)
    }

    LaunchedEffect(timerRunning, timerSeconds) {
        if (timerRunning && timerSeconds > 0) {
            delay(1000)
            timerSeconds -= 1
            if (timerSeconds == 0) { timerRunning = false; message = "Przerwa zakończona" }
        }
    }
    LaunchedEffect(page, exerciseIndex, completedSets, timerSeconds, timerRunning, elapsedBeforeCurrentSegment, workoutSegmentStartedAt) {
        if (page == Page.WORKOUT) {
            val elapsed = elapsedBeforeCurrentSegment +
                if (workoutSegmentStartedAt > 0L) System.currentTimeMillis() - workoutSegmentStartedAt else 0L
            planRepository.saveWorkoutSession(
                WorkoutSession(
                    exerciseIndex, completedSets, timerSeconds, elapsed,
                    completedSetsByExercise + (exerciseIndex to completedSets),
                    timerSecondsByExercise + (exerciseIndex to timerSeconds),
                )
            )
        }
    }
    LaunchedEffect(page) {
        if (page == Page.WORKOUT) {
            while (true) {
                delay(15_000)
                val elapsed = elapsedBeforeCurrentSegment +
                    if (workoutSegmentStartedAt > 0L) System.currentTimeMillis() - workoutSegmentStartedAt else 0L
                planRepository.saveWorkoutSession(
                    WorkoutSession(
                        exerciseIndex, completedSets, timerSeconds, elapsed,
                        completedSetsByExercise + (exerciseIndex to completedSets),
                        timerSecondsByExercise + (exerciseIndex to timerSeconds),
                    )
                )
            }
        }
    }
    LaunchedEffect(message) { if (message.isNotBlank()) { delay(2400); message = "" } }

    val startNewWorkout = {
        exerciseIndex = 0
        completedSets = emptySet()
        completedSetsByExercise = emptyMap()
        timerSeconds = plan.exercises.firstOrNull()?.rest ?: 0
        timerSecondsByExercise = plan.exercises.firstOrNull()?.let { mapOf(0 to it.rest) } ?: emptyMap()
        timerRunning = false
        elapsedBeforeCurrentSegment = 0L
        workoutSegmentStartedAt = System.currentTimeMillis()
        hasActiveSession = true
        page = Page.WORKOUT
    }
    val resumeWorkout = {
        timerRunning = false
        if (workoutSegmentStartedAt == 0L) workoutSegmentStartedAt = System.currentTimeMillis()
        hasActiveSession = true
        page = Page.WORKOUT
    }

    val scheme = if (darkTheme) darkColorScheme(
        primary = Lavender, onPrimary = Night, secondary = LavenderBright, onSecondary = Night,
        background = Night, surface = SurfaceNight, onBackground = OnNight, onSurface = OnNight,
        surfaceVariant = SurfaceRaised, onSurfaceVariant = MutedNight, outline = BorderNight,
        error = Color(0xFFFFB4AB), onError = Color(0xFF690005),
    ) else lightColorScheme(
        primary = Color(0xFF7651A8), onPrimary = Color.White, secondary = Color(0xFF67558B),
        background = Color(0xFFF8F5FC), surface = Color.White, onBackground = Color(0xFF1D1923),
        onSurface = Color(0xFF1D1923), surfaceVariant = Color(0xFFEDE7F4), onSurfaceVariant = Color(0xFF625C69),
    )

    MaterialTheme(colorScheme = scheme) {
        val colors = MaterialTheme.colorScheme
        Scaffold(
            containerColor = colors.background,
            bottomBar = { if (page != Page.WORKOUT && page != Page.HISTORY_DETAIL) BottomNavigationBar(page) { page = it } },
        ) { insets ->
            Box(Modifier.fillMaxSize().padding(insets)) {
                when (page) {
                    Page.HOME -> HomeScreen(
                        prompt, { prompt = it.take(240); generationError = null }, history, plan, hasPlan,
                        hasActiveSession, generating, generationError,
                        onSettings = { page = Page.SETTINGS }, onPlans = { page = Page.PLANS }, onStats = { page = Page.STATS },
                        onStart = { if (!hasPlan || plan.exercises.isEmpty()) message = "Najpierw wygeneruj plan treningowy." else if (hasActiveSession) resumeWorkout() else startNewWorkout() },
                        onGenerate = {
                            if (prompt.isNotBlank() && !generating) {
                                generating = true; generationError = null
                                scope.launch {
                                    try {
                                        check(FirebaseApp.getApps(context).isNotEmpty()) { "Skonfiguruj Firebase: dodaj app/google-services.json i włącz Firebase AI Logic. Instrukcja jest w README.md." }
                                        val generated = generator.generate(prompt, metric)
                                        plan = generated; hasPlan = true; saved = false
                                        hasActiveSession = false
                                        planRepository.clearWorkoutSession()
                                        planRepository.savePlan(generated)
                                        prefs.edit().putString("prompt", prompt).putBoolean("saved", false).apply()
                                        page = Page.PLAN
                                    } catch (error: Exception) {
                                        generationError = error.message?.takeIf { it.isNotBlank() } ?: "Nie udało się połączyć z Gemini. Sprawdź Firebase i internet."
                                    } finally { generating = false }
                                }
                            }
                        },
                    )
                    Page.PLAN -> PlanScreen(
                        plan, saved, hasActiveSession, onBack = { page = Page.HOME },
                        onSave = { saved = !saved; prefs.edit().putBoolean("saved", saved).apply(); message = if (saved) "Plan zapisany" else "Plan usunięty z zapisanych" },
                        onEditPrompt = { page = Page.HOME },
                        onSettings = { page = Page.SETTINGS },
                        onStart = { if (hasActiveSession) resumeWorkout() else startNewWorkout() },
                    )
                    Page.WORKOUT -> if (plan.exercises.isNotEmpty()) WorkoutScreen(
                        plan.exercises[exerciseIndex], exerciseIndex, plan.exercises.size, completedSets,
                        timerSeconds, timerRunning,
                        onToggleSet = { i ->
                            completedSets = if (i in completedSets) completedSets - i else completedSets + i
                            completedSetsByExercise = completedSetsByExercise + (exerciseIndex to completedSets)
                        },
                        onTimer = {
                            if (timerRunning) timerRunning = false
                            else {
                                if (timerSeconds <= 0) timerSeconds = plan.exercises[exerciseIndex].rest
                                timerRunning = true
                            }
                        },
                        onResetTimer = { timerRunning = false; timerSeconds = plan.exercises[exerciseIndex].rest; timerSecondsByExercise = timerSecondsByExercise + (exerciseIndex to timerSeconds) },
                        onCompleteAllSets = { completedSets = (1..plan.exercises[exerciseIndex].sets).toSet(); completedSetsByExercise = completedSetsByExercise + (exerciseIndex to completedSets) },
                        onPrevious = {
                            if (exerciseIndex > 0) {
                                completedSetsByExercise = completedSetsByExercise + (exerciseIndex to completedSets)
                                timerSecondsByExercise = timerSecondsByExercise + (exerciseIndex to timerSeconds)
                                timerRunning = false
                                exerciseIndex--
                                completedSets = completedSetsByExercise[exerciseIndex].orEmpty()
                                timerSeconds = timerSecondsByExercise[exerciseIndex] ?: plan.exercises[exerciseIndex].rest
                            }
                        },
                        onNext = {
                            if (completedSets.size < plan.exercises[exerciseIndex].sets) {
                                message = "Zaznacz serie albo wybierz „Zaznacz wszystkie”."
                            } else if (exerciseIndex < plan.exercises.lastIndex) {
                                completedSetsByExercise = completedSetsByExercise + (exerciseIndex to completedSets)
                                timerSecondsByExercise = timerSecondsByExercise + (exerciseIndex to timerSeconds)
                                exerciseIndex++
                                completedSets = completedSetsByExercise[exerciseIndex].orEmpty()
                                timerRunning = false
                                timerSeconds = timerSecondsByExercise[exerciseIndex] ?: plan.exercises[exerciseIndex].rest
                            }
                            else {
                                val now = System.currentTimeMillis()
                                val elapsed = elapsedBeforeCurrentSegment +
                                    if (workoutSegmentStartedAt > 0L) now - workoutSegmentStartedAt else 0L
                                val minutes = (elapsed / 60_000L).toInt().coerceAtLeast(1)
                                history = history + WorkoutHistoryEntry(now, minutes, plan.title, plan)
                                planRepository.saveHistory(history)
                                planRepository.clearWorkoutSession()
                                hasActiveSession = false
                                timerRunning = false
                                page = Page.STATS
                                message = "Trening ukończony i zapisany"
                            }
                        },
                        onPauseTimer = { timerRunning = false },
                        onExit = {
                            timerRunning = false
                            elapsedBeforeCurrentSegment += if (workoutSegmentStartedAt > 0L) {
                                System.currentTimeMillis() - workoutSegmentStartedAt
                            } else 0L
                            workoutSegmentStartedAt = 0L
                            planRepository.saveWorkoutSession(WorkoutSession(exerciseIndex, completedSets, timerSeconds, elapsedBeforeCurrentSegment, completedSetsByExercise + (exerciseIndex to completedSets), timerSecondsByExercise + (exerciseIndex to timerSeconds)))
                            hasActiveSession = true
                            page = Page.PLAN
                        },
                        onSettings = {
                            timerRunning = false
                            elapsedBeforeCurrentSegment += if (workoutSegmentStartedAt > 0L) {
                                System.currentTimeMillis() - workoutSegmentStartedAt
                            } else 0L
                            workoutSegmentStartedAt = 0L
                            planRepository.saveWorkoutSession(WorkoutSession(exerciseIndex, completedSets, timerSeconds, elapsedBeforeCurrentSegment, completedSetsByExercise + (exerciseIndex to completedSets), timerSecondsByExercise + (exerciseIndex to timerSeconds)))
                            page = Page.SETTINGS
                        },
                    ) else page = Page.HOME
                    Page.PLANS -> PlansScreen(
                        plan, hasPlan, saved, history, hasActiveSession,
                        selectedWeekStart = selectedWeekStart,
                        onWeekChange = changeSelectedWeek,
                        onSettings = { page = Page.SETTINGS },
                        onOpenPlan = { if (hasPlan) page = Page.PLAN else page = Page.HOME },
                        onStart = { if (hasPlan) { if (hasActiveSession) resumeWorkout() else startNewWorkout() } else page = Page.HOME },
                        onCreate = { page = Page.HOME },
                        onOpenHistory = openHistoryEntry,
                    )
                    Page.STATS -> StatsScreen(
                        history,
                        selectedWeekStart = selectedWeekStart,
                        onWeekChange = changeSelectedWeek,
                        onHistory = { page = Page.PLANS },
                        onOpenHistory = openHistoryEntry,
                        onSettings = { page = Page.SETTINGS },
                    )
                    Page.SETTINGS -> SettingsScreen(
                        darkTheme, { darkTheme = it; prefs.edit().putBoolean("darkTheme", it).apply() },
                        metric, { metric = it; prefs.edit().putBoolean("metric", it).apply() },
                        onBack = { page = Page.HOME },
                    )
                    Page.HISTORY_DETAIL -> selectedHistoryEntry?.let { entry ->
                        WorkoutHistoryDetailScreen(
                            entry = entry,
                            hasActiveSession = hasActiveSession,
                            onBack = { selectedHistoryEntry = null; page = historyDetailOrigin },
                            onRepeat = {
                                val historicalPlan = entry.plan
                                if (historicalPlan != null) {
                                    plan = historicalPlan
                                    hasPlan = true
                                    saved = false
                                    prompt = historicalPlan.prompt
                                    prefs.edit().putString("prompt", historicalPlan.prompt).putBoolean("saved", false).apply()
                                    planRepository.savePlan(historicalPlan)
                                    planRepository.clearWorkoutSession()
                                    exerciseIndex = 0
                                    completedSets = emptySet()
                                    completedSetsByExercise = emptyMap()
                                    val firstExerciseRest = historicalPlan.exercises.firstOrNull()?.rest ?: 0
                                    timerSeconds = firstExerciseRest
                                    timerSecondsByExercise = if (historicalPlan.exercises.isEmpty()) emptyMap() else mapOf(0 to firstExerciseRest)
                                    timerRunning = false
                                    elapsedBeforeCurrentSegment = 0L
                                    workoutSegmentStartedAt = System.currentTimeMillis()
                                    hasActiveSession = true
                                    selectedHistoryEntry = null
                                    message = "Powtarzasz trening z historii"
                                    page = Page.WORKOUT
                                }
                            },
                        )
                    } ?: run { page = Page.PLANS }
                }
                if (message.isNotBlank()) Snackbar(Modifier.align(Alignment.BottomCenter).padding(16.dp), containerColor = colors.inverseSurface, contentColor = colors.inverseOnSurface) { Text(message) }
            }
        }
    }
}

