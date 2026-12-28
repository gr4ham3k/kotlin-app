package com.example.fitplan

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Night = Color(0xFF100F15)
private val SurfaceNight = Color(0xFF1B1922)
private val SurfaceRaised = Color(0xFF24212D)
private val Lavender = Color(0xFFC9A7FF)
private val LavenderBright = Color(0xFFB88CFF)
private val OnNight = Color(0xFFF4F0FA)
private val MutedNight = Color(0xFFA9A3B2)
private val BorderNight = Color(0xFF34303D)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (FirebaseApp.initializeApp(this) != null) installAppCheckProvider()
        setContent { FitPlanApp(getSharedPreferences("fitplan", MODE_PRIVATE)) }
    }
}

internal data class Exercise(val name: String, val detail: String, val sets: Int, val reps: String, val rest: Int, val description: String)
internal data class Plan(val title: String, val goal: String, val level: String, val minutes: Int, val prompt: String, val exercises: List<Exercise>)
internal data class WorkoutHistoryEntry(val completedAt: Long, val durationMinutes: Int, val planTitle: String)
private enum class Page { HOME, PLAN, WORKOUT, PLANS, STATS, SETTINGS }

private fun emptyPlan() = Plan("Brak wygenerowanego planu", "", "", 0, "", emptyList())

@Composable
private fun FitPlanApp(prefs: android.content.SharedPreferences) {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val generator = remember { GeminiWorkoutPlanGenerator() }
    var page by remember { mutableStateOf(Page.HOME) }
    var prompt by remember { mutableStateOf(prefs.getString("prompt", "") ?: "") }
    val restoredPlan = remember { readPlan(prefs) }
    var plan by remember { mutableStateOf(restoredPlan ?: emptyPlan()) }
    var hasPlan by remember { mutableStateOf(restoredPlan != null) }
    var saved by remember { mutableStateOf(prefs.getBoolean("saved", false) && restoredPlan != null) }
    var history by remember { mutableStateOf(readHistory(prefs)) }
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
                                        savePlan(prefs, generated)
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
                        onTimer = { timerSeconds = plan.exercises[exerciseIndex].rest; timerRunning = true },
                        onNext = {
                            if (exerciseIndex < plan.exercises.lastIndex) { exerciseIndex++; completedSets = emptySet(); timerRunning = false; timerSeconds = 0 }
                            else {
                                val now = System.currentTimeMillis()
                                val minutes = ((now - workoutStartedAt) / 60_000L).toInt().coerceAtLeast(1)
                                history = history + WorkoutHistoryEntry(now, minutes, plan.title)
                                saveHistory(prefs, history); timerRunning = false; page = Page.STATS; message = "Trening ukończony i zapisany"
                            }
                        },
                        onExit = { timerRunning = false; page = Page.PLAN },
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

@Composable
private fun AppHeader(onSettings: (() -> Unit)? = null, onBack: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 16.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onBack != null) IconButton(onClick = onBack, modifier = Modifier.size(42.dp)) { Icon(Icons.Default.ArrowBack, "Wróć") }
        Surface(shape = RoundedCornerShape(13.dp), color = MaterialTheme.colorScheme.primary) { Icon(Icons.Default.Bolt, null, Modifier.padding(8.dp).size(20.dp), tint = MaterialTheme.colorScheme.onPrimary) }
        Text("FitPlan", Modifier.padding(start = 9.dp).weight(1f), color = MaterialTheme.colorScheme.onBackground, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        if (onSettings != null) IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Ustawienia", tint = MaterialTheme.colorScheme.onSurface) }
    }
}

@Composable
private fun HomeScreen(
    prompt: String, onPrompt: (String) -> Unit, history: List<WorkoutHistoryEntry>, plan: Plan, hasPlan: Boolean,
    generating: Boolean, error: String?, onSettings: () -> Unit, onPlans: () -> Unit, onStart: () -> Unit, onGenerate: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    LazyColumn(contentPadding = PaddingValues(bottom = 22.dp)) {
        item { AppHeader(onSettings = onSettings) }
        item {
            Column(Modifier.padding(horizontal = 20.dp)) {
                Text(todayLabel(), color = colors.onSurfaceVariant, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 1.sp)
                Text("Cześć! Gotowy na trening?", Modifier.padding(top = 7.dp, bottom = 18.dp), color = colors.onBackground, fontSize = 27.sp, lineHeight = 32.sp, fontWeight = FontWeight.Bold)
                Card(shape = RoundedCornerShape(26.dp), colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant)) {
                    Column(Modifier.background(Brush.linearGradient(listOf(Color(0xFF2A2139), colors.surfaceVariant))).padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.AutoAwesome, null, tint = colors.primary, modifier = Modifier.size(17.dp))
                            Text("  PLANER AI", color = colors.primary, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                        }
                        Text("Trenuj mądrze z AI", Modifier.padding(top = 10.dp), color = colors.onSurface, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        Text("Opisz, jak chcesz trenować, a AI przygotuje plan dopasowany do Ciebie.", Modifier.padding(top = 5.dp, bottom = 14.dp), color = colors.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp)
                        OutlinedTextField(
                            value = prompt, onValueChange = { onPrompt(it.take(240)) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
                            placeholder = { Text("Np. 30-minutowy trening całego ciała w domu, bez sprzętu…", fontSize = 13.sp, lineHeight = 18.sp) },
                            leadingIcon = { Icon(Icons.Default.EditNote, null) },
                            supportingText = { Text("${prompt.length}/240", Modifier.fillMaxWidth(), textAlign = androidx.compose.ui.text.style.TextAlign.End) },
                            shape = RoundedCornerShape(16.dp), keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = colors.primary, unfocusedBorderColor = colors.outline),
                        )
                        Text("PRZYKŁADOWE TRENINGI", Modifier.padding(top = 5.dp, bottom = 8.dp), color = colors.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp), modifier = Modifier.fillMaxWidth()) {
                            listOf("Trening w domu", "Siła i mięśnie", "Szybkie cardio").forEach { example ->
                                SuggestionChip(onClick = { onPrompt(examplePrompt(example)) }, label = { Text(example, fontSize = 10.sp, maxLines = 1) }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(20.dp))
                            }
                        }
                        if (error != null) Text(error, Modifier.fillMaxWidth().padding(top = 10.dp), color = colors.error, fontSize = 12.sp, lineHeight = 17.sp)
                        Button(onClick = onGenerate, enabled = prompt.isNotBlank() && !generating, modifier = Modifier.fillMaxWidth().padding(top = 10.dp).height(50.dp), shape = RoundedCornerShape(15.dp)) {
                            if (generating) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Text("  Przygotowuję plan…", fontWeight = FontWeight.Bold) }
                            else { Icon(Icons.Default.AutoAwesome, null, Modifier.size(18.dp)); Text("  Generuj plan", fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
        item {
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ActionCard(Icons.Default.CalendarMonth, "Przeglądaj plan", "Zobacz harmonogram", onPlans)
                ActionCard(Icons.Default.PlayArrow, "Rozpocznij trening", if (hasPlan) plan.title else "Trening całego ciała", onStart)
            }
        }
        item {
            SectionHeading("Twoja aktywność", "Szczegóły", onPlans, Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 10.dp))
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricCard(Icons.Default.TaskAlt, "${history.size}", "ukończonych treningów", Modifier.weight(1f))
                MetricCard(Icons.Default.Schedule, formatHours(history.sumOf { it.durationMinutes }), "czasu treningu", Modifier.weight(1f))
            }
        }
        item {
            SectionHeading("Ostatni trening", "Historia", onPlans, Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 10.dp))
            val latest = history.lastOrNull()
            if (latest != null) HistoryCard(latest, Modifier.padding(horizontal = 20.dp))
            else EmptyCard("Ukończony trening pojawi się tutaj. Możesz wygenerować własny plan powyżej.", Modifier.padding(horizontal = 20.dp))
        }
    }
}

private fun examplePrompt(value: String) = when (value) {
    "Trening w domu" -> "30-minutowy trening całego ciała w domu, bez sprzętu"
    "Siła i mięśnie" -> "Trening siłowy na budowę mięśni z hantlami"
    else -> "20-minutowy trening cardio bez sprzętu"
}

@Composable
private fun ActionCard(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Card(onClick = onClick, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = colors.surface)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(12.dp), color = colors.surfaceVariant) { Icon(icon, null, Modifier.padding(10.dp).size(22.dp), tint = colors.primary) }
            Column(Modifier.padding(start = 12.dp).weight(1f)) { Text(title, color = colors.onSurface, fontSize = 14.sp, fontWeight = FontWeight.SemiBold); Text(subtitle, color = colors.onSurfaceVariant, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            Icon(Icons.Default.ChevronRight, null, tint = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun SectionHeading(title: String, action: String? = null, onAction: (() -> Unit)? = null, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f), color = MaterialTheme.colorScheme.onBackground, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        if (action != null && onAction != null) TextButton(onClick = onAction) { Text(action) }
    }
}

@Composable
private fun MetricCard(icon: ImageVector, value: String, label: String, modifier: Modifier = Modifier) {
    Card(modifier, shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp)) {
            Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(value, Modifier.padding(top = 7.dp), color = MaterialTheme.colorScheme.onSurface, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 11.sp, lineHeight = 14.sp)
        }
    }
}

@Composable
private fun PlanScreen(plan: Plan, saved: Boolean, onBack: () -> Unit, onSave: () -> Unit, onStart: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        AppHeader(onBack = onBack)
        LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 14.dp)) {
            item {
                AssistChip(onClick = {}, label = { Text("Plan gotowy") }, leadingIcon = { Icon(Icons.Default.TaskAlt, null) })
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(plan.title, color = colors.onBackground, fontSize = 26.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold)
                        Text("Dopasowany do Twojego celu", Modifier.padding(top = 4.dp), color = colors.onSurfaceVariant, fontSize = 13.sp)
                    }
                    IconButton(onClick = onSave) { Icon(if (saved) Icons.Default.Favorite else Icons.Default.FavoriteBorder, if (saved) "Usuń z zapisanych" else "Zapisz plan", tint = colors.primary) }
                }
                Card(Modifier.fillMaxWidth().padding(top = 17.dp, bottom = 20.dp), shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("TWÓJ CEL", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                        Text(plan.prompt, Modifier.padding(top = 7.dp), color = colors.onSurface, fontSize = 13.sp, lineHeight = 18.sp)
                        Row(Modifier.fillMaxWidth().padding(top = 15.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            PlanFact("CEL", plan.goal); PlanFact("POZIOM", plan.level); PlanFact("CZAS", "${plan.minutes} min")
                        }
                    }
                }
                SectionHeading("Plan ćwiczeń", "${plan.exercises.size} ćwiczenia")
            }
            itemsIndexed(plan.exercises) { index, exercise -> ExercisePlanCard(index, exercise) }
        }
        Button(onClick = onStart, modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp).height(54.dp), shape = RoundedCornerShape(16.dp)) { Icon(Icons.Default.PlayArrow, null); Text("  Rozpocznij trening", fontWeight = FontWeight.Bold) }
    }
}

@Composable
private fun PlanFact(label: String, value: String) {
    Column(Modifier.widthIn(max = 110.dp)) { Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 9.sp, fontWeight = FontWeight.Bold); Text(value, Modifier.padding(top = 3.dp), color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) }
}

@Composable
private fun ExercisePlanCard(index: Int, exercise: Exercise) {
    val colors = MaterialTheme.colorScheme
    Card(Modifier.fillMaxWidth().padding(top = 9.dp), shape = RoundedCornerShape(17.dp), colors = CardDefaults.cardColors(containerColor = colors.surface)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.Top) {
            Surface(shape = RoundedCornerShape(12.dp), color = colors.surfaceVariant) { Text("${index + 1}", Modifier.padding(horizontal = 12.dp, vertical = 10.dp), color = colors.primary, fontWeight = FontWeight.Bold) }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(exercise.name, color = colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(exercise.detail, Modifier.padding(top = 3.dp), color = colors.onSurfaceVariant, fontSize = 12.sp, lineHeight = 16.sp)
                Text("${exercise.sets} serie  ·  ${exercise.reps}", Modifier.padding(top = 7.dp), color = colors.onSurface, fontSize = 11.sp)
                Text("Odpoczynek ${exercise.rest} s", Modifier.padding(top = 3.dp), color = colors.primary, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun WorkoutScreen(exercise: Exercise, index: Int, total: Int, checked: Set<Int>, timer: Int, running: Boolean, onToggleSet: (Int) -> Unit, onTimer: () -> Unit, onNext: () -> Unit, onExit: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
        AppHeader(onBack = onExit)
        Row(Modifier.fillMaxWidth().padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Ćwiczenie ${index + 1} z $total", Modifier.weight(1f), color = colors.onSurfaceVariant, fontSize = 13.sp)
            Text("${(index * 100 / total)}%", color = colors.primary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
        LinearProgressIndicator(progress = { index / total.toFloat() }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp), color = colors.primary, trackColor = colors.surfaceVariant)
        Card(Modifier.fillMaxWidth().padding(top = 21.dp), shape = RoundedCornerShape(23.dp), colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant)) {
            Column(Modifier.padding(19.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Verified, null, tint = colors.primary, modifier = Modifier.size(16.dp)); Text("  WSKAZÓWKA TECHNICZNA", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp) }
                Text("ĆWICZENIE ${"%02d".format(index + 1)}", Modifier.padding(top = 18.dp), color = colors.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
                Text(exercise.name, Modifier.padding(top = 5.dp), color = colors.onSurface, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text(exercise.description, Modifier.padding(top = 8.dp), color = colors.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp)
                Text("${exercise.sets} serie  ·  ${exercise.reps}", Modifier.padding(top = 14.dp), color = colors.primary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Text("TWOJE SERIE", Modifier.padding(top = 22.dp, bottom = 9.dp), color = colors.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
        (1..exercise.sets).forEach { setNo ->
            val done = setNo in checked
            Card(onClick = { onToggleSet(setNo) }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp), shape = RoundedCornerShape(15.dp), colors = CardDefaults.cardColors(containerColor = if (done) colors.secondaryContainer else colors.surface)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = CircleShape, color = if (done) colors.primary else colors.surfaceVariant, modifier = Modifier.size(36.dp)) { Box(contentAlignment = Alignment.Center) { if (done) Icon(Icons.Default.Check, null, tint = colors.onPrimary, modifier = Modifier.size(19.dp)) else Text("$setNo", color = colors.onSurface, fontWeight = FontWeight.Bold) } }
                    Column(Modifier.padding(start = 12.dp).weight(1f)) { Text("Seria $setNo", color = colors.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Text(if (done) "Wykonana" else "Do wykonania", color = colors.onSurfaceVariant, fontSize = 11.sp) }
                    Text(exercise.reps, color = colors.onSurface, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(19.dp), colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant)) {
            Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("CZAS PRZERWY", color = colors.onSurfaceVariant, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp); Text(if (running || timer > 0) "%02d:%02d".format(timer / 60, timer % 60) else "${exercise.rest} s", Modifier.padding(top = 3.dp), color = colors.onSurface, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
                FilledTonalButton(onClick = onTimer, shape = RoundedCornerShape(12.dp)) { Icon(Icons.Default.Timer, null); Text(if (running) "  Timer działa" else "  Uruchom timer", fontWeight = FontWeight.Bold, fontSize = 12.sp) }
            }
        }
        Button(onClick = onNext, enabled = checked.size == exercise.sets, modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp).height(51.dp), shape = RoundedCornerShape(15.dp)) {
            Text(if (checked.size < exercise.sets) "Zaznacz wszystkie serie" else if (index == total - 1) "Zakończ trening" else "Następne ćwiczenie", fontWeight = FontWeight.Bold)
            if (checked.size == exercise.sets) Icon(if (index == total - 1) Icons.Default.Check else Icons.Default.ArrowForward, null, Modifier.padding(start = 7.dp))
        }
    }
}

@Composable
private fun PlansScreen(plan: Plan, hasPlan: Boolean, saved: Boolean, history: List<WorkoutHistoryEntry>, onOpenPlan: () -> Unit, onStart: () -> Unit, onCreate: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        AppHeader()
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 20.dp)) {
            item {
                Text("TWÓJ HARMONOGRAM", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text("Moje plany", Modifier.padding(top = 5.dp), color = colors.onBackground, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text("Zapisane treningi i Twoja aktywność", Modifier.padding(top = 4.dp, bottom = 17.dp), color = colors.onSurfaceVariant, fontSize = 13.sp)
                if (hasPlan) {
                    Card(shape = RoundedCornerShape(21.dp), colors = CardDefaults.cardColors(containerColor = colors.surfaceVariant)) {
                        Column(Modifier.padding(17.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.AutoAwesome, null, tint = colors.primary, modifier = Modifier.size(16.dp)); Text("  ${if (saved) "ZAPISANY PLAN" else "AKTUALNY PLAN"}", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp) }
                            Text(plan.title, Modifier.padding(top = 9.dp), color = colors.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text("${plan.goal}  ·  ${plan.minutes} min  ·  ${plan.exercises.size} ćwiczenia", Modifier.padding(top = 4.dp), color = colors.onSurfaceVariant, fontSize = 12.sp)
                            Row(Modifier.fillMaxWidth().padding(top = 15.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                OutlinedButton(onClick = onOpenPlan, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Text("Zobacz plan") }
                                Button(onClick = onStart, modifier = Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Icon(Icons.Default.PlayArrow, null); Text(" Start") }
                            }
                        }
                    }
                    Text("TEN TYDZIEŃ", Modifier.padding(top = 23.dp, bottom = 9.dp), color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
                    WeekStrip(history)
                } else {
                    EmptyCard("Wygeneruj swój pierwszy plan, a pojawi się tutaj razem z tygodniowym podsumowaniem.")
                    Button(onClick = onCreate, modifier = Modifier.fillMaxWidth().padding(top = 11.dp), shape = RoundedCornerShape(13.dp)) { Icon(Icons.Default.Add, null); Text("  Utwórz nowy plan") }
                }
                SectionHeading("Historia treningów", "${history.size}", modifier = Modifier.padding(top = 22.dp, bottom = 10.dp))
            }
            if (history.isEmpty()) item { EmptyCard("Po ukończeniu treningu zapiszesz go w historii.") }
            itemsIndexed(history.reversed()) { _, entry -> HistoryCard(entry, Modifier.padding(bottom = 8.dp)) }
        }
    }
}

@Composable
private fun WeekStrip(history: List<WorkoutHistoryEntry>) {
    val colors = MaterialTheme.colorScheme
    val today = Calendar.getInstance()
    val start = (today.clone() as Calendar).apply { firstDayOfWeek = Calendar.MONDAY; set(Calendar.DAY_OF_WEEK, Calendar.MONDAY) }
    val dayLabels = listOf("Pn", "Wt", "Śr", "Cz", "Pt", "So", "Nd")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        dayLabels.forEachIndexed { index, label ->
            val day = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, index) }
            val isToday = day.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR) && day.get(Calendar.YEAR) == today.get(Calendar.YEAR)
            val hasWorkout = history.any { entry -> val c = Calendar.getInstance().apply { timeInMillis = entry.completedAt }; c.get(Calendar.YEAR) == day.get(Calendar.YEAR) && c.get(Calendar.DAY_OF_YEAR) == day.get(Calendar.DAY_OF_YEAR) }
            Column(Modifier.weight(1f).clip(RoundedCornerShape(13.dp)).background(if (isToday) colors.primaryContainer else colors.surface).padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, color = colors.onSurfaceVariant, fontSize = 10.sp)
                Text("${day.get(Calendar.DAY_OF_MONTH)}", Modifier.padding(top = 4.dp), color = if (isToday) colors.onPrimaryContainer else colors.onSurface, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Icon(if (hasWorkout) Icons.Default.CheckCircle else Icons.Default.Circle, null, Modifier.padding(top = 5.dp).size(10.dp), tint = if (hasWorkout) colors.primary else colors.outline)
            }
        }
    }
}

@Composable
private fun HistoryCard(entry: WorkoutHistoryEntry, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    Card(modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = colors.surface)) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(12.dp), color = colors.surfaceVariant) { Column(Modifier.width(44.dp).padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) { Text(SimpleDateFormat("dd", Locale("pl")).format(Date(entry.completedAt)), color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold); Text(SimpleDateFormat("MMM", Locale("pl")).format(Date(entry.completedAt)).uppercase(), color = colors.primary, fontSize = 8.sp, fontWeight = FontWeight.Bold) } }
            Column(Modifier.padding(start = 12.dp).weight(1f)) { Text(entry.planTitle, color = colors.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp); Text("${formatMinutes(entry.durationMinutes)}  ·  ${SimpleDateFormat("d MMM · HH:mm", Locale("pl")).format(Date(entry.completedAt))}", color = colors.onSurfaceVariant, fontSize = 11.sp) }
            Icon(Icons.Default.CheckCircle, null, tint = colors.primary, modifier = Modifier.size(19.dp))
        }
    }
}

@Composable
private fun StatsScreen(history: List<WorkoutHistoryEntry>, onHistory: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val weekCount = history.count { System.currentTimeMillis() - it.completedAt < 7L * 24 * 60 * 60 * 1000 }
    val avg = if (history.isEmpty()) 0 else history.sumOf { it.durationMinutes } / history.size
    Column(Modifier.fillMaxSize()) {
        AppHeader()
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 20.dp)) {
            item {
                Text("TWÓJ POSTĘP", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text("Statystyki", Modifier.padding(top = 5.dp), color = colors.onBackground, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                Text("Twoja regularność w jednym miejscu", Modifier.padding(top = 4.dp, bottom = 17.dp), color = colors.onSurfaceVariant, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard(Icons.Default.EmojiEvents, "${history.size}", "ukończonych treningów", Modifier.weight(1f))
                    MetricCard(Icons.Default.Schedule, formatHours(history.sumOf { it.durationMinutes }), "łączny czas", Modifier.weight(1f))
                }
                Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard(Icons.Default.TrendingUp, "$weekCount", "w ostatnich 7 dniach", Modifier.weight(1f))
                    MetricCard(Icons.Default.AvTimer, if (avg > 0) "$avg min" else "—", "średnio na trening", Modifier.weight(1f))
                }
                Card(Modifier.fillMaxWidth().padding(top = 14.dp), shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = colors.surface)) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Aktywność tygodniowa", color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("${weekCount} ${if (weekCount == 1) "trening" else "treningów"} w tym tygodniu", Modifier.padding(top = 3.dp), color = colors.onSurfaceVariant, fontSize = 12.sp)
                        WeeklyChart(history, Modifier.fillMaxWidth().height(128.dp).padding(top = 14.dp))
                    }
                }
                SectionHeading("Ostatnie treningi", "Zobacz wszystkie", onHistory, Modifier.padding(top = 23.dp, bottom = 10.dp))
            }
            if (history.isEmpty()) item { EmptyCard("Statystyki pojawią się po ukończeniu pierwszego treningu.") }
            itemsIndexed(history.reversed().take(5)) { _, entry -> HistoryCard(entry, Modifier.padding(bottom = 8.dp)) }
        }
    }
}

@Composable
private fun WeeklyChart(history: List<WorkoutHistoryEntry>, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val today = Calendar.getInstance()
    val start = (today.clone() as Calendar).apply { firstDayOfWeek = Calendar.MONDAY; set(Calendar.DAY_OF_WEEK, Calendar.MONDAY) }
    val labels = listOf("Pn", "Wt", "Śr", "Cz", "Pt", "So", "Nd")
    Row(modifier, horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
        labels.forEachIndexed { index, label ->
            val day = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_MONTH, index) }
            val count = history.count { e -> val c = Calendar.getInstance().apply { timeInMillis = e.completedAt }; c.get(Calendar.YEAR) == day.get(Calendar.YEAR) && c.get(Calendar.DAY_OF_YEAR) == day.get(Calendar.DAY_OF_YEAR) }
            Column(Modifier.weight(1f).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                if (count > 0) Text("$count", color = colors.onSurfaceVariant, fontSize = 9.sp)
                Box(Modifier.padding(top = 3.dp).width(17.dp).fillMaxHeight((count.coerceAtMost(3) / 3f).coerceAtLeast(0.06f)).clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp)).background(if (count > 0) colors.primary else colors.surfaceVariant))
                Text(label, Modifier.padding(top = 5.dp), color = colors.onSurfaceVariant, fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun SettingsScreen(dark: Boolean, onDark: (Boolean) -> Unit, metric: Boolean, onMetric: (Boolean) -> Unit, notifications: Boolean, onNotifications: (Boolean) -> Unit, reminders: Boolean, onReminders: (Boolean) -> Unit, onBack: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxSize()) {
        AppHeader(onBack = onBack)
        LazyColumn(contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 22.dp)) {
            item {
                Text("DOPASUJ APLIKACJĘ", color = colors.primary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
                Text("Ustawienia", Modifier.padding(top = 5.dp, bottom = 20.dp), color = colors.onBackground, fontSize = 27.sp, fontWeight = FontWeight.Bold)
                SettingsGroup("Wygląd") {
                    SettingsSwitch(Icons.Default.DarkMode, "Motyw aplikacji", if (dark) "Ciemny" else "Jasny", dark, onDark)
                }
                SettingsGroup("Trening") {
                    SettingsSwitch(Icons.Default.Straighten, "Jednostki treningowe", if (metric) "Metryczne" else "Imperialne", metric, onMetric)
                }
                SettingsGroup("Powiadomienia") {
                    SettingsSwitch(Icons.Default.Notifications, "Powiadomienia", "Wiadomości i aktualizacje", notifications, onNotifications)
                    HorizontalDivider(Modifier.padding(start = 55.dp), color = colors.outlineVariant)
                    SettingsSwitch(Icons.Default.Alarm, "Przypomnienia o treningu", "30 min przed treningiem", reminders, onReminders)
                }
                SettingsGroup("Informacje") {
                    SettingsInfo(Icons.Default.Info, "Informacje o aplikacji", "Wersja 1.0.0")
                    HorizontalDivider(Modifier.padding(start = 55.dp), color = colors.outlineVariant)
                    SettingsInfo(Icons.Default.Shield, "Prywatność", "Polityka prywatności")
                }
                Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(shape = RoundedCornerShape(13.dp), color = colors.primary) { Icon(Icons.Default.Bolt, null, Modifier.padding(8.dp).size(21.dp), tint = colors.onPrimary) }
                    Text("FitPlan", Modifier.padding(top = 8.dp), color = colors.onSurface, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                    Text("Trenuj mądrze. Czuj się lepiej.", color = colors.onSurfaceVariant, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Text(title, Modifier.padding(top = 16.dp, bottom = 8.dp), color = colors.onSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    Card(shape = RoundedCornerShape(18.dp), colors = CardDefaults.cardColors(containerColor = colors.surface), content = content)
}

@Composable
private fun SettingsSwitch(icon: ImageVector, title: String, subtitle: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = colors.primary, modifier = Modifier.size(21.dp))
        Column(Modifier.padding(start = 12.dp).weight(1f)) { Text(title, color = colors.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Text(subtitle, color = colors.onSurfaceVariant, fontSize = 11.sp) }
        Switch(checked = checked, onCheckedChange = onChecked)
    }
}

@Composable
private fun SettingsInfo(icon: ImageVector, title: String, subtitle: String) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = colors.primary, modifier = Modifier.size(21.dp))
        Column(Modifier.padding(start = 12.dp).weight(1f)) { Text(title, color = colors.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 13.sp); Text(subtitle, color = colors.onSurfaceVariant, fontSize = 11.sp) }
        Icon(Icons.Default.ChevronRight, null, tint = colors.onSurfaceVariant)
    }
}

@Composable
private fun EmptyCard(text: String, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) { Text(text, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, lineHeight = 19.sp) }
}

@Composable
private fun BottomNavigationBar(page: Page, onPage: (Page) -> Unit) {
    val colors = MaterialTheme.colorScheme
    NavigationBar(containerColor = colors.surface, tonalElevation = 4.dp) {
        val items = listOf(Triple(Page.HOME, Icons.Default.Home, "Strona główna"), Triple(Page.PLANS, Icons.Default.Assignment, "Moje plany"), Triple(Page.STATS, Icons.Default.BarChart, "Statystyki"))
        items.forEach { (target, icon, label) -> NavigationBarItem(
            selected = page == target, onClick = { onPage(target) },
            icon = { Icon(icon, contentDescription = label) }, label = { Text(label, fontSize = 10.sp, maxLines = 1) },
            colors = NavigationBarItemDefaults.colors(selectedIconColor = colors.primary, selectedTextColor = colors.primary, indicatorColor = colors.secondaryContainer, unselectedIconColor = colors.onSurfaceVariant, unselectedTextColor = colors.onSurfaceVariant),
        ) }
    }
}

private fun todayLabel(): String = SimpleDateFormat("EEEE, d MMMM", Locale("pl", "PL")).format(Date()).replaceFirstChar { it.uppercase() }
private fun formatMinutes(minutes: Int): String = when { minutes <= 0 -> "czas nieznany"; minutes < 60 -> "$minutes min"; else -> "${minutes / 60} h ${minutes % 60} min" }
private fun formatHours(minutes: Int): String = String.format(Locale("pl", "PL"), "%.1f h", minutes / 60.0)

private fun readPlan(prefs: android.content.SharedPreferences): Plan? = try {
    val json = prefs.getString("currentPlan", null)?.let(::JSONObject) ?: return null
    val array = json.getJSONArray("exercises")
    val exercises = (0 until array.length()).map { index -> val item = array.getJSONObject(index); Exercise(item.getString("name"), item.getString("detail"), item.getInt("sets"), item.getString("reps"), item.getInt("rest"), item.getString("description")) }
    Plan(json.getString("title"), json.getString("goal"), json.getString("level"), json.getInt("minutes"), json.getString("prompt"), exercises)
} catch (_: Exception) { null }

private fun savePlan(prefs: android.content.SharedPreferences, plan: Plan) {
    val exercises = JSONArray()
    plan.exercises.forEach { exercises.put(JSONObject().put("name", it.name).put("detail", it.detail).put("sets", it.sets).put("reps", it.reps).put("rest", it.rest).put("description", it.description)) }
    val json = JSONObject().put("title", plan.title).put("goal", plan.goal).put("level", plan.level).put("minutes", plan.minutes).put("prompt", plan.prompt).put("exercises", exercises)
    prefs.edit().putString("currentPlan", json.toString()).apply()
}

private fun readHistory(prefs: android.content.SharedPreferences): List<WorkoutHistoryEntry> = try {
    val array = JSONArray(prefs.getString("history", "[]") ?: "[]")
    (0 until array.length()).mapNotNull { index -> val value = array.get(index); when (value) {
        is JSONObject -> WorkoutHistoryEntry(value.getLong("completedAt"), value.getInt("durationMinutes"), value.optString("planTitle", "Trening"))
        is Number -> WorkoutHistoryEntry(value.toLong(), 0, "Trening")
        else -> null
    } }
} catch (_: Exception) { emptyList() }

private fun saveHistory(prefs: android.content.SharedPreferences, history: List<WorkoutHistoryEntry>) {
    val array = JSONArray()
    history.forEach { array.put(JSONObject().put("completedAt", it.completedAt).put("durationMinutes", it.durationMinutes).put("planTitle", it.planTitle)) }
    prefs.edit().putString("history", array.toString()).apply()
}
