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
    var plan by remember { mutableStateOf(restoredPlan ?: emptyPlan()) }
    var hasPlan by remember { mutableStateOf(restoredPlan != null) }
    var saved by remember { mutableStateOf(prefs.getBoolean("saved", false) && restoredPlan != null) }
    var history by remember { mutableStateOf(planRepository.readHistory()) }
    var darkTheme by remember { mutableStateOf(prefs.getBoolean("darkTheme", true)) }
    var metric by remember { mutableStateOf(prefs.getBoolean("metric", true)) }
    var notifications by remember { mutableStateOf(prefs.getBoolean("notifications", true)) }
    var reminders by remember { mutableStateOf(prefs.getBoolean("reminders", false)) }
    var exerciseIndex by remember { mutableIntStateOf(0) }
    var completedSets by remember { mutableStateOf(setOf<Int>()) }
    var timerSeconds by remember { mutableIntStateOf(0) }
    var timerRunning by remember { mutableStateOf(false) }
    var workoutStartedAt by remember { mutableLongStateOf(0L) }
    var generating by remember { mutableStateOf(false) }
    var generationError by remember { mutableStateOf<String?>(null) }
    var message by remember { mutableStateOf("") }

    LaunchedEffect(timerRunning, timerSeconds) {
        if (timerRunning && timerSeconds > 0) {
            delay(1000)
            timerSeconds -= 1
            if (timerSeconds == 0) { timerRunning = false; message = "Przerwa zakończona" }
        }
    }
    LaunchedEffect(message) { if (message.isNotBlank()) { delay(2400); message = "" } }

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
            bottomBar = { if (page != Page.WORKOUT) BottomNavigationBar(page) { page = it } },
        ) { insets ->
            Box(Modifier.fillMaxSize().padding(insets)) {
                when (page) {
                    Page.HOME -> HomeScreen(
                        prompt, { prompt = it.take(240); generationError = null }, history, plan, hasPlan,
                        generating, generationError,
                        onSettings = { page = Page.SETTINGS }, onPlans = { page = Page.PLANS },
                        onStart = { if (hasPlan && plan.exercises.isNotEmpty()) { exerciseIndex = 0; completedSets = emptySet(); workoutStartedAt = System.currentTimeMillis(); page = Page.WORKOUT } else message = "Najpierw wygeneruj plan treningowy." },
                        onGenerate = {
                            if (prompt.isNotBlank() && !generating) {
                                generating = true; generationError = null
                                scope.launch {
                                    try {
                                        check(FirebaseApp.getApps(context).isNotEmpty()) { "Skonfiguruj Firebase: dodaj app/google-services.json i włącz Firebase AI Logic. Instrukcja jest w README.md." }
                                        val generated = generator.generate(prompt, "Sprawność i siła", "Początkujący", 30)
                                        plan = generated; hasPlan = true; saved = false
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
                        plan, saved, onBack = { page = Page.HOME },
                        onSave = { saved = !saved; prefs.edit().putBoolean("saved", saved).apply(); message = if (saved) "Plan zapisany" else "Plan usunięty z zapisanych" },
                        onStart = { exerciseIndex = 0; completedSets = emptySet(); workoutStartedAt = System.currentTimeMillis(); page = Page.WORKOUT },
                    )
                    Page.WORKOUT -> if (plan.exercises.isNotEmpty()) WorkoutScreen(
                        plan.exercises[exerciseIndex], exerciseIndex, plan.exercises.size, completedSets,
                        timerSeconds, timerRunning,
                        onToggleSet = { i -> completedSets = if (i in completedSets) completedSets - i else completedSets + i },
                        onTimer = {
                            if (timerRunning) {
                                timerRunning = false
                                timerSeconds = 0
                            } else {
                                if (timerSeconds == 0) timerSeconds = plan.exercises[exerciseIndex].rest
                                timerRunning = true
                            }
                        },
                        onCompleteAllSets = { completedSets = (1..plan.exercises[exerciseIndex].sets).toSet() },
                        onNext = {
                            if (exerciseIndex < plan.exercises.lastIndex) { exerciseIndex++; completedSets = emptySet(); timerRunning = false; timerSeconds = 0 }
                            else {
                                val now = System.currentTimeMillis()
                                val minutes = ((now - workoutStartedAt) / 60_000L).toInt().coerceAtLeast(1)
                                history = history + WorkoutHistoryEntry(now, minutes, plan.title)
                                planRepository.saveHistory(history); timerRunning = false; page = Page.STATS; message = "Trening ukończony i zapisany"
                            }
                        },
                        onExit = { timerRunning = false; timerSeconds = 0; page = Page.PLAN },
                    ) else page = Page.HOME
                    Page.PLANS -> PlansScreen(
                        plan, hasPlan, saved, history,
                        onOpenPlan = { if (hasPlan) page = Page.PLAN else page = Page.HOME },
                        onStart = { if (hasPlan) { exerciseIndex = 0; completedSets = emptySet(); workoutStartedAt = System.currentTimeMillis(); page = Page.WORKOUT } else page = Page.HOME },
                        onCreate = { page = Page.HOME },
                    )
                    Page.STATS -> StatsScreen(history, onHistory = { page = Page.PLANS })
                    Page.SETTINGS -> SettingsScreen(
                        darkTheme, { darkTheme = it; prefs.edit().putBoolean("darkTheme", it).apply() },
                        metric, { metric = it; prefs.edit().putBoolean("metric", it).apply() },
                        notifications, { notifications = it; prefs.edit().putBoolean("notifications", it).apply() },
                        reminders, { reminders = it; prefs.edit().putBoolean("reminders", it).apply() },
                        onBack = { page = Page.HOME },
                    )
                }
                if (message.isNotBlank()) Snackbar(Modifier.align(Alignment.BottomCenter).padding(16.dp), containerColor = colors.inverseSurface, contentColor = colors.inverseOnSurface) { Text(message) }
            }
        }
    }
}

